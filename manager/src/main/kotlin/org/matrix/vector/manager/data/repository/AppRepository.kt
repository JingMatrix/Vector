package org.matrix.vector.manager.data.repository
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.matrix.vector.manager.data.model.AppInfo
import org.matrix.vector.manager.data.model.ModuleDetectionCache
import org.matrix.vector.ipc.PackageBrief
import org.matrix.vector.manager.ipc.DaemonClient
import org.matrix.vector.manager.logW
import org.matrix.vector.ui.module.MATCH_ANY_USER

/** Fetches and caches the list of installed applications from the daemon. */
class AppRepository(
    private val daemonClient: DaemonClient,
    private val packageManager: PackageManager,
    private val moduleDetection: ModuleDetectionCache,
    private val scope: CoroutineScope,
) {
    @Volatile private var cachedApps: List<AppInfo>? = null
    @Volatile private var cachedModulePackages: Set<String>? = null

    /**
     * Bumped by every [invalidate], so a read already in flight when one lands can tell.
     *
     * That read has by definition missed whatever the package event carried, and writing its answer
     * into the cache afterwards would hold the stale list until the *next* event — on a device
     * where nothing else changes, indefinitely. The counter is sampled when a read starts and again
     * before it publishes: on a mismatch the answer still goes back to the caller who asked for it,
     * because it is the best that read can offer, but it is not cached for anyone else.
     */
    private val generation = AtomicInteger(0)

    /** Guards [inFlight] alone. Never held across a fetch — that is what lets a fetch be shared. */
    private val lock = Mutex()

    /**
     * The enumeration running right now, so concurrent callers join it rather than each start one.
     *
     * Enumerating is expensive in a way the call site cannot see: the daemon answers
     * `getInstalledPackagesFromAllUsers` with `filterNoProcess = true` by asking the package
     * manager for the full component list of every installed package, several hundred of them on a
     * normal device. The scope editor asks twice at once — once from `load`, once for the module
     * packages it filters by — and with a cold cache both used to go through. That is issue #917:
     * any install or uninstall drops the cache, so the next module's scope screen ran two of those
     * enumerations against each other and sat on its spinner until they finished.
     *
     * Started on the application scope rather than the caller's, so leaving the screen part-way
     * through does not throw the work away: the next visit finds the cache warm rather than paying
     * for the same enumeration again.
     *
     * Retired by the next reader that finds it finished rather than by the job itself. A fetch that
     * succeeded has filled the cache, so the check above this one answers before the field is ever
     * consulted; a fetch that failed deliberately cached nothing, and dropping the finished job is
     * exactly what lets the next caller retry instead of joining a failure for the life of the
     * process.
     */
    private var inFlight: Deferred<List<AppInfo>>? = null

    /** The same arrangement for [moduleScanPackages], which asks the daemon a different question. */
    @Volatile private var cachedModuleScan: List<PackageInfo>? = null

    private val moduleScanLock = Mutex()

    private var moduleScanInFlight: Deferred<Result<List<PackageInfo>>>? = null

    /**
     * Drops the cache so the next read goes back to the daemon.
     *
     * Called from the package added, replaced and removed broadcasts: without it a module installed
     * while the manager is open would not appear for the life of the process.
     */
    fun invalidate() {
        generation.incrementAndGet()
        cachedApps = null
        cachedModulePackages = null
        cachedModuleScan = null
    }

    /**
     * The raw package list the Modules panel scans, shared the same way [getInstalledApps] is.
     *
     * A second enumeration rather than a filter over the first, because the two ask the daemon
     * different questions: this one wants `MATCH_ANY_USER` and uninstalled packages so a module
     * held only by a work profile is still seen, and it must *not* set `filterNoProcess`, because a
     * module with no components of its own is still a module.
     *
     * Shared because a package event arrives twice by design — once from the platform, once from
     * the daemon's re-broadcast — so one install started two full enumerations and a churning
     * device kept dozens alive. Each pulls every package with its metadata, per user, against a
     * binder heap that is a fixed megabyte: one report has 409 `binder_alloc_buf ... failed, no
     * address space` with 687 buffers outstanding.
     *
     * Answers a [Result] rather than a bare list: a failed enumeration is not a device with no
     * packages, and the caller has to be able to tell. Only a success is cached.
     *
     * [refresh] is for the caller that already knows the cache is stale. Only a package
     * broadcast drops it, so a pull would otherwise hand back the list it was pulled to replace,
     * and a post-uninstall reload would redraw what it had just removed.
     */
    suspend fun moduleScanPackages(refresh: Boolean = false): Result<List<PackageInfo>> {
        if (!refresh) {
            cachedModuleScan?.let {
                return Result.success(it)
            }
        }
        val job =
            moduleScanLock.withLock {
                if (refresh) {
                    // Under the lock, so a reader arriving behind this one cannot still be served
                    // the list the refresh exists to replace.
                    cachedModuleScan = null
                } else {
                    cachedModuleScan?.let {
                        return Result.success(it)
                    }
                }
                // A refresh joins a live enumeration rather than racing a second one: never
                // running two at once is the point of sharing them, and a pull is the one input a
                // person can repeat as fast as they can move their thumb.
                moduleScanInFlight?.takeIf { it.isActive }
                    ?: scope.async(Dispatchers.IO) { fetchModuleScanPackages() }
                        .also { moduleScanInFlight = it }
            }
        return job.await()
    }

    private suspend fun fetchModuleScanPackages(): Result<List<PackageInfo>> {
        val startedAt = generation.get()
        val flags =
            PackageManager.GET_META_DATA or
                PackageManager.MATCH_UNINSTALLED_PACKAGES or
                MATCH_ANY_USER

        val result = daemonClient.getInstalledPackagesFromAllUsers(flags, filterNoProcess = false)
        val briefs = result.getOrElse { return Result.failure(it) }
        val packages = briefs.mapNotNull { it.toPackageInfo() }
        if (generation.get() == startedAt) cachedModuleScan = packages
        return Result.success(packages)
    }

    private fun ApplicationInfo.setField(name: String, value: Any?) {
        runCatching {
            var cls: Class<*>? = ApplicationInfo::class.java
            while (cls != null) {
                try {
                    val f = cls.getDeclaredField(name)
                    f.isAccessible = true
                    f.set(this, value)
                    return
                } catch (_: NoSuchFieldException) {
                    cls = cls.superclass
                }
            }
            throw NoSuchFieldException("No field $name in ApplicationInfo hierarchy")
        }.onFailure { logW("appinfo: field $name not set", it) }
    }

    private fun PackageBrief.toPackageInfo(): PackageInfo? {
        val app =
            runCatching { packageManager.getApplicationInfo(packageName, 0) }
                .getOrNull()
                ?: return null
        return PackageInfo().apply {
            this.packageName = this@toPackageInfo.packageName
            versionCode = this@toPackageInfo.versionCode.toInt()
            versionName = this@toPackageInfo.versionName
            lastUpdateTime = this@toPackageInfo.lastUpdateTime
            firstInstallTime = this@toPackageInfo.firstInstallTime
            applicationInfo = app
        }
    }

    suspend fun getInstalledApps(): List<AppInfo> {
        cachedApps?.let {
            return it
        }
        val job =
            lock.withLock {
                // Re-read under the lock. A fetch that finished while this call was waiting has
                // already published, and joining a job only to learn what the field beside it now
                // holds is a suspension for nothing.
                cachedApps?.let {
                    return it
                }
                inFlight?.takeIf { it.isActive }
                    ?: scope.async(Dispatchers.IO) { fetchInstalledApps() }.also { inFlight = it }
            }
        return job.await()
    }

    private suspend fun fetchInstalledApps(): List<AppInfo> {
        val startedAt = generation.get()
        val flags = PackageManager.MATCH_UNINSTALLED_PACKAGES or PackageManager.GET_META_DATA

        val result = daemonClient.getInstalledPackagesFromAllUsers(flags, filterNoProcess = true)
        val failure = result.exceptionOrNull()
        if (failure != null) {
            if (failure !is CancellationException) {
                logW("apps: installed package list unavailable from daemon", failure)
            }
            return emptyList()
        }

        val packages = result.getOrNull() ?: emptyList()
        val PER_USER_RANGE = 100000

        val appList =
            packages.mapNotNull { brief ->
                val isSystem = (brief.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                // FLAG_IS_GAME was replaced by the category in API 26 and is deprecated, but an
                // app built before that still ships it and sets no category, so both are read.
                @Suppress("DEPRECATION")
                val isGame =
                    brief.category == ApplicationInfo.CATEGORY_GAME ||
                        (brief.flags and ApplicationInfo.FLAG_IS_GAME) != 0

                val userId = brief.uid / PER_USER_RANGE

                val appInfo =
                    runCatching { packageManager.getApplicationInfo(brief.packageName, 0) }
                        .getOrNull()
                        ?: return@mapNotNull null

                val resolvedName =
                    runCatching { packageManager.getApplicationLabel(appInfo).toString() }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: brief.packageName

                AppInfo(
                    packageName = brief.packageName,
                    userId = userId,
                    appName = resolvedName,
                    isSystemApp = isSystem,
                    isGame = isGame,
                    isSelectedInScope = false, // To be merged later in the ViewModel
                    isRecommended = false,
                    lastUpdateTime = brief.lastUpdateTime,
                    firstInstallTime = brief.firstInstallTime,
                    versionCode = brief.versionCode,
                    applicationInfo = appInfo,
                )
            }

        if (generation.get() == startedAt) cachedApps = appList
        return appList
    }

    /**
     * Which installed packages are themselves Xposed modules.
     *
     * Answering this means putting every installed package through module detection, which opens
     * the APK of any it has not seen before, so it is computed once per process and held until the
     * app list is invalidated. The scope screen needs it on open — modules are hidden from the
     * hookable-app list by default — and paying that cost on every scope screen would be a visible
     * stall each time.
     *
     * Through the shared [ModuleDetectionCache] rather than straight to `ModuleDetection`, so a
     * package the Modules panel has already inspected is a map lookup here, and stays one across a
     * cold start.
     */
    suspend fun modulePackages(): Set<String> =
        withContext(Dispatchers.IO) {
            cachedModulePackages?.let {
                return@withContext it
            }
            val startedAt = generation.get()
            val packages =
                getInstalledApps()
                    .asSequence()
                    .filter {
                        moduleDetection
                            .inspect(
                                it.applicationInfo,
                                packageManager,
                                it.versionCode,
                                it.lastUpdateTime,
                            )
                            .isModule
                    }
                    .map { it.packageName }
                    .toSet()
            if (generation.get() == startedAt) cachedModulePackages = packages
            packages
        }
}
