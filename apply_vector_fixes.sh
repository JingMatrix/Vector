#!/usr/bin/env bash
set -euo pipefail

# Every edit below is applied by exact string match. If the string is not found, the
# script stops rather than silently doing nothing, so a partial apply never goes unnoticed.
ROOT="$(pwd)"
say() { printf '\n== %s\n' "$*"; }
fail() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

# Replace first occurrence of literal $2 with $3 inside file $1. Fails if $2 not present.
replace_once() {
  local file="$1" find="$2" repl="$3"
  [ -f "$file" ] || fail "missing file: $file"
  if ! grep -qF -- "$find" "$file"; then
    fail "anchor not found in $file: ${find:0:80}"
  fi
  python3 - "$file" "$find" "$repl" <<'PY'
import sys
path, find, repl = sys.argv[1], sys.argv[2], sys.argv[3]
src = open(path, 'r', encoding='utf-8').read()
if find not in src:
    sys.stderr.write("anchor disappeared before replace: " + find[:80] + "\n")
    sys.exit(2)
src = src.replace(find, repl, 1)
open(path, 'w', encoding='utf-8').write(src)
PY
}

# Append $2 to file $1 unless already present.
append_once() {
  local file="$1" text="$2"
  [ -f "$file" ] || fail "missing file: $file"
  if grep -qF -- "$text" "$file"; then return; fi
  printf '%s\n' "$text" >> "$file"
}

# Write $2 to file $1, but only if the file does not already contain $3 (idempotency marker).
write_once() {
  local file="$1" content="$2" marker="$3"
  if [ -f "$file" ] && grep -qF -- "$marker" "$file"; then return; fi
  mkdir -p "$(dirname "$file")"
  printf '%s\n' "$content" > "$file"
}

# Ensure an import line exists exactly once.
ensure_import() {
  local file="$1" imp="$2"
  [ -f "$file" ] || fail "missing file: $file"
  if grep -qF -- "$imp" "$file"; then return; fi
  # Insert after the last existing import line if there is one, else after the package line.
  python3 - "$file" "$imp" <<'PY'
import sys, re
path, imp = sys.argv[1], sys.argv[2]
lines = open(path, 'r', encoding='utf-8').read().splitlines()
last = -1
for i, l in enumerate(lines):
    if re.match(r'^\s*import\s', l):
        last = i
if last >= 0:
    lines.insert(last + 1, imp)
else:
    pkg = -1
    for i, l in enumerate(lines):
        if l.startswith('package '):
            pkg = i
            break
    lines.insert(pkg + 1 if pkg >= 0 else 0, imp)
open(path, 'w', encoding='utf-8').write('\n'.join(lines) + '\n')
PY
}

############################ #1075 ############################
say "#1075 module-updated notification toggle"

replace_once ./daemon/src/main/kotlin/org/matrix/vector/daemon/data/PreferenceStore.kt \
'  fun isScopeRequestBlocked(pkg: String): Boolean =' \
'  fun isModuleUpdatedNotificationEnabled(): Boolean =
      getModulePrefs("lspd", 0, "config")["enable_module_updated_notification"] as? Boolean ?: true

  fun setModuleUpdatedNotification(enabled: Boolean) =
      updateModulePref("lspd", 0, "config", "enable_module_updated_notification", enabled)

  fun isScopeRequestBlocked(pkg: String): Boolean ='

replace_once ./daemon/src/main/kotlin/org/matrix/vector/daemon/system/NotificationManager.kt \
'  fun notifyModuleUpdated(
      modulePackageName: String,
      moduleUserId: Int,
      enabled: Boolean,
      systemModule: Boolean
  ) {
    val context = FakeContext()' \
'  fun notifyModuleUpdated(
      modulePackageName: String,
      moduleUserId: Int,
      enabled: Boolean,
      systemModule: Boolean
  ) {
    if (!org.matrix.vector.daemon.data.PreferenceStore.isModuleUpdatedNotificationEnabled()) return
    val context = FakeContext()'

replace_once ./services/manager-service/src/main/aidl/org/matrix/vector/ipc/IManagerService.aidl \
'    const int PROTOCOL_VERSION = 3;' \
'    const int PROTOCOL_VERSION = 4;'

replace_once ./services/manager-service/src/main/aidl/org/matrix/vector/ipc/IManagerService.aidl \
'    void setStatusNotificationEnabled(boolean enabled);' \
'    void setStatusNotificationEnabled(boolean enabled);

    /**
     * Whether the daemon posts a notice when a module is updated, or when a freshly installed
     * module has not been activated yet. True on a device where nobody has said otherwise.
     */
    boolean isModuleUpdatedNotificationEnabled();

    /**
     * Sets that. Takes effect from the next notice; nothing already on screen is taken down.
     */
    void setModuleUpdatedNotificationEnabled(boolean enabled);'

replace_once ./daemon/src/main/kotlin/org/matrix/vector/daemon/ipc/ManagerService.kt \
'  override fun optimizePackage(packageName: String) = PackageOptimizer.optimize(packageName)' \
'  override fun isModuleUpdatedNotificationEnabled() =
      PreferenceStore.isModuleUpdatedNotificationEnabled()

  override fun setModuleUpdatedNotificationEnabled(enabled: Boolean) {
    PreferenceStore.setModuleUpdatedNotification(enabled)
  }

  override fun optimizePackage(packageName: String) = PackageOptimizer.optimize(packageName)'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ipc/DaemonClient.kt \
'    suspend fun isVerboseLogEnabled(): Result<Boolean> = runIpc { it.isVerboseLogEnabled }' \
'    suspend fun isModuleUpdatedNotificationEnabled(): Result<Boolean> = runIpc {
        it.isModuleUpdatedNotificationEnabled
    }

    suspend fun setModuleUpdatedNotificationEnabled(enabled: Boolean): Result<Unit> = runIpc {
        it.setModuleUpdatedNotificationEnabled(enabled)
    }

    suspend fun isVerboseLogEnabled(): Result<Boolean> = runIpc { it.isVerboseLogEnabled }'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/HomeViewModel.kt \
'    private val _statusNotification = MutableStateFlow(true)
    val statusNotification: StateFlow<Boolean> = _statusNotification.asStateFlow()' \
'    private val _statusNotification = MutableStateFlow(true)
    val statusNotification: StateFlow<Boolean> = _statusNotification.asStateFlow()

    // True is the daemon default, as `statusNotification` above is.
    private val _moduleUpdatedNotification = MutableStateFlow(true)
    val moduleUpdatedNotification: StateFlow<Boolean> = _moduleUpdatedNotification.asStateFlow()'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/HomeViewModel.kt \
'        daemon
            .isStatusNotificationEnabled()
            .onSuccess { enabled ->
                _statusNotification.value = enabled' \
'        daemon
            .isModuleUpdatedNotificationEnabled()
            .onSuccess { _moduleUpdatedNotification.value = it }
            .onFailure { e -> logW("status: module-updated notification toggle unread", e) }
        daemon
            .isStatusNotificationEnabled()
            .onSuccess { enabled ->
                _statusNotification.value = enabled'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/HomeViewModel.kt \
'    fun setForcedLauncherIcons(force: Boolean) {' \
'    fun setModuleUpdatedNotification(enabled: Boolean) {
        viewModelScope.launch {
            daemon
                .setModuleUpdatedNotificationEnabled(enabled)
                .onSuccess { _moduleUpdatedNotification.value = enabled }
                .onFailure { e ->
                    logE("framework: setting module-updated notification to $enabled failed", e)
                }
        }
    }

    fun setForcedLauncherIcons(force: Boolean) {'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/SystemStatusScreen.kt \
'    val hiddenIcon by viewModel.hiddenIcon.collectAsStateWithLifecycle()' \
'    val hiddenIcon by viewModel.hiddenIcon.collectAsStateWithLifecycle()
    val moduleUpdatedNotification by
        viewModel.moduleUpdatedNotification.collectAsStateWithLifecycle()'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/SystemStatusScreen.kt \
'            item {
                FrameworkToggle(
                    title = stringResource(R.string.force_launcher_icons),
                    subtitle = stringResource(R.string.force_launcher_icons_summary),
                    checked = hiddenIcon,
                    enabled = daemonAlive,
                    onCheckedChange = viewModel::setForcedLauncherIcons,
                )
            }' \
'            item {
                FrameworkToggle(
                    title = stringResource(R.string.force_launcher_icons),
                    subtitle = stringResource(R.string.force_launcher_icons_summary),
                    checked = hiddenIcon,
                    enabled = daemonAlive,
                    onCheckedChange = viewModel::setForcedLauncherIcons,
                )
            }
            item {
                FrameworkToggle(
                    title = stringResource(R.string.module_updated_notification),
                    subtitle = stringResource(R.string.module_updated_notification_summary),
                    checked = moduleUpdatedNotification,
                    enabled = daemonAlive,
                    onCheckedChange = viewModel::setModuleUpdatedNotification,
                )
            }'

append_once ./manager/src/main/res/values/strings.xml \
'    <string name="module_updated_notification">Module update notice</string>'

replace_once ./manager/src/main/res/values/strings.xml \
'    <string name="module_updated_notification">Module update notice</string>' \
'    <string name="module_updated_notification">Module update notice</string>
    <string name="module_updated_notification_summary">A notice in the shade when a module is updated, or when a newly installed one has not been activated yet.</string>'

############################ #1077 ############################
say "#1077 splash toggle"

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/data/repository/SettingsRepository.kt \
'    fun setFloatingNav(enabled: Boolean) {' \
'    private val _splashEnabled = MutableStateFlow(prefs.getBoolean("splash_enabled", true))
    val splashEnabled: StateFlow<Boolean> = _splashEnabled.asStateFlow()

    fun setSplashEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("splash_enabled", enabled).apply()
        _splashEnabled.value = enabled
    }

    fun setFloatingNav(enabled: Boolean) {'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/MainActivity.kt \
'                    VectorTheme { SplashGate { VectorApp() } }' \
'                    val splash by ServiceLocator.settings.splashEnabled.collectAsState()
                    VectorTheme {
                        if (splash) SplashGate { VectorApp() } else VectorApp()
                    }'

ensure_import ./manager/src/main/kotlin/org/matrix/vector/manager/ui/MainActivity.kt \
'import androidx.compose.runtime.collectAsState'

ensure_import ./manager/src/main/kotlin/org/matrix/vector/manager/ui/MainActivity.kt \
'import androidx.compose.runtime.getValue'

ensure_import ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/HomeAppearanceSheet.kt \
'import androidx.compose.material.icons.rounded.Animation'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/HomeAppearanceSheet.kt \
'    val openExternally by settings.openLinksExternally.collectAsStateWithLifecycle()' \
'    val openExternally by settings.openLinksExternally.collectAsStateWithLifecycle()
    val splash by settings.splashEnabled.collectAsStateWithLifecycle()'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/HomeAppearanceSheet.kt \
'            ToggleRow(
                title = stringResource(R.string.settings_open_externally),
                icon = Icons.Rounded.OpenInBrowser,
                subtitle = stringResource(R.string.settings_open_externally_summary),
                checked = openExternally,
                onCheckedChange = settings::setOpenLinksExternally,
            )' \
'            ToggleRow(
                title = stringResource(R.string.settings_open_externally),
                icon = Icons.Rounded.OpenInBrowser,
                subtitle = stringResource(R.string.settings_open_externally_summary),
                checked = openExternally,
                onCheckedChange = settings::setOpenLinksExternally,
            )
            ToggleRow(
                title = stringResource(R.string.settings_splash),
                icon = Icons.Rounded.Animation,
                subtitle = stringResource(R.string.settings_splash_summary),
                checked = splash,
                onCheckedChange = settings::setSplashEnabled,
            )'

replace_once ./manager/src/main/res/values/strings.xml \
'    <string name="settings_open_externally_summary">Off: GitHub pages open inside Vector.</string>' \
'    <string name="settings_open_externally_summary">Off: GitHub pages open inside Vector.</string>
    <string name="settings_splash">Opening animation</string>
    <string name="settings_splash_summary">Show the Winged Victory while Vector starts. Off: the app appears as soon as the daemon has answered.</string>'

############################ #1078 ############################
say "#1078 motion speed"

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/data/repository/SettingsRepository.kt \
'    fun setSplashEnabled(enabled: Boolean) {' \
'    private val _motionScale = MutableStateFlow(prefs.getFloat("motion_scale", 1f))
    val motionScale: StateFlow<Float> = _motionScale.asStateFlow()

    fun setMotionScale(scale: Float) {
        val clamped = scale.coerceIn(0f, 2f)
        prefs.edit().putFloat("motion_scale", clamped).apply()
        _motionScale.value = clamped
    }

    fun setSplashEnabled(enabled: Boolean) {'

write_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/theme/ScaledMotionScheme.kt \
'package org.matrix.vector.manager.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme

/**
 * The expressive scheme with every tween duration multiplied by [scale].
 *
 * Only durations move: delays, easings and spring stiffnesses stay as Material defines them,
 * because this answers "how long is a transition" and not "how does one move". A scale of zero is
 * a snap rather than a zero-millisecond tween, so a reader who asked for no motion gets one frame.
 */
class ScaledMotionScheme(
    private val delegate: MotionScheme,
    private val scale: Float,
) : MotionScheme {

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> =
        delegate.defaultSpatialSpec<T>().scaled()

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> =
        delegate.fastSpatialSpec<T>().scaled()

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> =
        delegate.slowSpatialSpec<T>().scaled()

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
        delegate.defaultEffectsSpec<T>().scaled()

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> =
        delegate.fastEffectsSpec<T>().scaled()

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> =
        delegate.slowEffectsSpec<T>().scaled()

    private fun <T> FiniteAnimationSpec<T>.scaled(): FiniteAnimationSpec<T> {
        if (scale <= 0f) return snap()
        if (this !is TweenSpec<T>) return this
        return tween(
            durationMillis = (durationMillis * scale).toInt().coerceAtLeast(1),
            delayMillis = delay,
            easing = easing,
        )
    }
}' \
'class ScaledMotionScheme'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/theme/Theme.kt \
'    MaterialExpressiveTheme(
        colorScheme = scheme,
        // The expressive motion scheme is what makes a state change feel caused rather than
        // scheduled. It drives the status indicator'"'"'s shape morph and the nav transitions.
        motionScheme = MotionScheme.expressive(),
        content = content,
    )' \
'    val scale by settings.motionScale.collectAsState()
    MaterialExpressiveTheme(
        colorScheme = scheme,
        // The expressive motion scheme is what makes a state change feel caused rather than
        // scheduled. It drives the status indicator'"'"'s shape morph and the nav transitions.
        // The scale is a reader preference; at 1 it is handed the stock scheme, so the common
        // case pays nothing for the wrapper.
        motionScheme =
            if (scale == 1f) MotionScheme.expressive()
            else ScaledMotionScheme(MotionScheme.expressive(), scale),
        content = content,
    )'

ensure_import ./manager/src/main/kotlin/org/matrix/vector/manager/ui/theme/Theme.kt \
'import org.matrix.vector.manager.ui.theme.ScaledMotionScheme'

# The Theme.kt file is in the same package, so the explicit import is legal but redundant;
# remove it to keep the file tidy.
python3 - <<'PY'
import re
p = './manager/src/main/kotlin/org/matrix/vector/manager/ui/theme/Theme.kt'
src = open(p, 'r', encoding='utf-8').read()
src = src.replace('import org.matrix.vector.manager.ui.theme.ScaledMotionScheme\n', '', 1)
open(p, 'w', encoding='utf-8').write(src)
PY

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/HomeAppearanceSheet.kt \
'    val splash by settings.splashEnabled.collectAsStateWithLifecycle()' \
'    val splash by settings.splashEnabled.collectAsStateWithLifecycle()
    val motion by settings.motionScale.collectAsStateWithLifecycle()'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/HomeAppearanceSheet.kt \
'            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SheetHeading(stringResource(R.string.settings_ambience), Icons.Rounded.Waves)' \
'            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SheetHeading(stringResource(R.string.appearance_motion), Icons.Rounded.Animation)
            ChoiceRow {
                listOf(0f, 0.5f, 1f, 1.5f).forEach { value ->
                    FilterChip(
                        selected = motion == value,
                        onClick = { settings.setMotionScale(value) },
                        label = { Text(motionLabel(value)) },
                    )
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SheetHeading(stringResource(R.string.settings_ambience), Icons.Rounded.Waves)'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/home/HomeAppearanceSheet.kt \
'private fun ThemeMode.labelRes(): Int =' \
'@androidx.compose.runtime.Composable
private fun motionLabel(value: Float): String =
    when (value) {
        0f -> stringResource(R.string.appearance_motion_off)
        0.5f -> stringResource(R.string.appearance_motion_fast)
        1f -> stringResource(R.string.appearance_motion_default)
        else -> stringResource(R.string.appearance_motion_slow)
    }

private fun ThemeMode.labelRes(): Int ='

replace_once ./manager/src/main/res/values/strings.xml \
'    <string name="appearance_amoled_summary">Saves power on OLED screens.</string>' \
'    <string name="appearance_amoled_summary">Saves power on OLED screens.</string>
    <string name="appearance_motion">Page animations</string>
    <string name="appearance_motion_off">Off</string>
    <string name="appearance_motion_fast">Fast</string>
    <string name="appearance_motion_default">Default</string>
    <string name="appearance_motion_slow">Slow</string>'

############################ #1079 ############################
say "#1079 module update check toggle"

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/data/repository/SettingsRepository.kt \
'    private val _mutedUpdates =' \
'    private val _moduleUpdateCheck = MutableStateFlow(prefs.getBoolean("module_update_check", true))
    val moduleUpdateCheck: StateFlow<Boolean> = _moduleUpdateCheck.asStateFlow()

    fun setModuleUpdateCheck(enabled: Boolean) {
        prefs.edit().putBoolean("module_update_check", enabled).apply()
        _moduleUpdateCheck.value = enabled
    }

    private val _mutedUpdates ='

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/modules/ModulesViewModel.kt \
'    val upgradable: StateFlow<Set<String>> = ServiceLocator.upgradablePackages

    val mutedUpgradable: StateFlow<Set<String>> = ServiceLocator.mutedUpgradablePackages' \
'    val upgradable: StateFlow<Set<String>> =
        combine(ServiceLocator.upgradablePackages, ServiceLocator.settings.moduleUpdateCheck) {
                packages,
                checks ->
                if (checks) packages else emptySet()
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val mutedUpgradable: StateFlow<Set<String>> =
        combine(ServiceLocator.mutedUpgradablePackages, ServiceLocator.settings.moduleUpdateCheck) {
                packages,
                checks ->
                if (checks) packages else emptySet()
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/modules/ModulesViewModel.kt \
'        ServiceLocator.appScope.launch { runCatching { ServiceLocator.store.refresh(false) } }' \
'        ServiceLocator.appScope.launch {
            if (ServiceLocator.settings.moduleUpdateCheck.value) {
                runCatching { ServiceLocator.store.refresh(false) }
            }
        }'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/modules/ModulesScreen.kt \
'            HorizontalDivider()
            ModuleSort.entries.forEach { option ->' \
'            HorizontalDivider()
            val updateCheck by
                ServiceLocator.settings.moduleUpdateCheck.collectAsStateWithLifecycle()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.modules_update_check)) },
                trailingIcon = {
                    Switch(
                        checked = updateCheck,
                        onCheckedChange = ServiceLocator.settings::setModuleUpdateCheck,
                    )
                },
                onClick = { ServiceLocator.settings.setModuleUpdateCheck(!updateCheck) },
            )
            HorizontalDivider()
            ModuleSort.entries.forEach { option ->'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/components/PackageActionMenu.kt \
'    val entry = entries[packageName]
    if (entry == null) {' \
'    val checksEnabled by settings.moduleUpdateCheck.collectAsStateWithLifecycle()
    if (!checksEnabled) {
        ActionDrawerItem(
            icon = Icons.Rounded.CloudOff,
            title = stringResource(R.string.action_update_check_disabled),
            subtitle = stringResource(R.string.action_update_check_disabled_summary),
            onClick = null,
        )
        HorizontalDivider(Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(4.dp))
        return
    }

    val entry = entries[packageName]
    if (entry == null) {'

replace_once ./manager/src/main/res/values/strings.xml \
'    <string name="modules_update_ignored">Ignored</string>' \
'    <string name="modules_update_ignored">Ignored</string>
    <string name="modules_update_check">Check for module updates</string>
    <string name="modules_update_check_summary">Off: no version check against the store, and no update badge on any module.</string>
    <string name="action_update_check_disabled">Update checks are off</string>
    <string name="action_update_check_disabled_summary">Turn them on in the Modules filter menu to see whether this module is out of date.</string>'

############################ #1076 ############################
say "#1076 system_server icon"

write_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/components/FrameworkIcon.kt \
'package org.matrix.vector.manager.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.matrix.vector.manager.R

/**
 * The system framework's own mark, standing in for the icon it does not have.
 *
 * `system_server` is not an installed package, so there is no icon to ask the package manager for
 * — and the row that used to borrow the first app'"'"'s ApplicationInfo to draw one showed a
 * different app on every device. It gets the Winged Victory, tinted as drawn.
 */
@Composable
fun FrameworkIcon(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Icon(
        painter = painterResource(id = R.drawable.ic_winged_victory),
        contentDescription = null,
        tint = Color.Unspecified,
        modifier = modifier.size(size),
    )
}' \
'fun FrameworkIcon('

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/modules/ScopeScreen.kt \
'        leadingContent = {
            // The ring is drawn outside the icon rather than tinting it: an app icon is the user'"'"'s
            // own landmark for finding a row and recolouring it would destroy that.
            AppIcon(
                applicationInfo = app.applicationInfo,
                contentDescription = null,
                size = 36.dp,
                modifier =
                    Modifier.border(width = 2.dp, color = ring, shape = CircleShape).padding(4.dp),
            )
        },' \
'        leadingContent = {
            // The ring is drawn outside the icon rather than tinting it: an app icon is the
            // reader'"'"'s own landmark for finding a row and recolouring it would destroy that.
            val iconModifier =
                Modifier.border(width = 2.dp, color = ring, shape = CircleShape).padding(4.dp)
            if (app.packageName == SYSTEM_FRAMEWORK_PACKAGE) {
                FrameworkIcon(modifier = iconModifier, size = 36.dp)
            } else {
                AppIcon(
                    applicationInfo = app.applicationInfo,
                    contentDescription = null,
                    size = 36.dp,
                    modifier = iconModifier,
                )
            }
        },'

ensure_import ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/modules/ScopeScreen.kt \
'import org.matrix.vector.manager.ui.components.FrameworkIcon'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/modules/ModulesScreen.kt \
'        icon = {
            AppIcon(
                applicationInfo = module.applicationInfo,
                contentDescription = null,
                size = ICON_SIZE,
            )
        },' \
'        icon = {
            if (module.packageName ==
                org.matrix.vector.manager.ui.screens.modules.ScopeViewModel.SYSTEM_FRAMEWORK_PACKAGE) {
                FrameworkIcon(size = ICON_SIZE)
            } else {
                AppIcon(
                    applicationInfo = module.applicationInfo,
                    contentDescription = null,
                    size = ICON_SIZE,
                )
            }
        },'

ensure_import ./manager/src/main/kotlin/org/matrix/vector/manager/ui/screens/modules/ModulesScreen.kt \
'import org.matrix.vector.manager.ui.components.FrameworkIcon'

replace_once ./manager/src/main/kotlin/org/matrix/vector/manager/ui/components/PackageActionMenu.kt \
'            AppIcon(applicationInfo = applicationInfo, contentDescription = null, size = 44.dp)
            Spacer(Modifier.width(16.dp))' \
'            if (isSystemFramework) {
                FrameworkIcon(size = 44.dp)
            } else {
                AppIcon(applicationInfo = applicationInfo, contentDescription = null, size = 44.dp)
            }
            Spacer(Modifier.width(16.dp))'

ensure_import ./manager/src/main/kotlin/org/matrix/vector/manager/ui/components/PackageActionMenu.kt \
'import org.matrix.vector.manager.ui.components.FrameworkIcon'

############################ #1136 ############################
say "#1136 auto-include installed apps"

replace_once ./daemon/src/main/kotlin/org/matrix/vector/daemon/data/ModuleDatabase.kt \
'  /**
   * The `mid` of a module row, or null.' \
'  /**
   * Appends [appPackage] to the scope of every module in [userId] that takes new apps.
   *
   * Incremental on purpose: [setModuleScope] rewrites the whole set and would race the scope
   * editor. One insert per matching module, one cache rebuild at the end.
   *
   * A module that fixes its own scope is left alone unless it already named this package — the
   * flag asks to follow new apps, not to overrule what the module said. The framework is stored
   * under user 0 whoever asked, so a package called `system` joins every holder'"'"'s scope.
   */
  fun appendAutoIncludedPackage(appPackage: String, userId: Int) {
    val modules = modulesIncludingNewApps(userId)
    if (modules.isEmpty()) return

    val db = dbHelper.writableDatabase
    var changed = false
    db.beginTransaction()
    try {
      for (modulePkg in modules) {
        ConfigCache.staticScopeOf(modulePkg)?.let { claimed ->
          if (appPackage !in claimed) continue
        }
        val mid = moduleIdOf(db, modulePkg) ?: continue
        val values =
            ContentValues().apply {
              put("mid", mid)
              put("app_pkg_name", appPackage)
              put("user_id", if (appPackage == "system") 0 else userId)
            }
        if (db.insertWithOnConflict("scope", null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1L) {
          changed = true
        }
      }
      db.setTransactionSuccessful()
    } catch (e: Exception) {
      Log.e(TAG, "Failed to auto-include $appPackage for user $userId", e)
    } finally {
      db.endTransaction()
    }
    if (changed) ConfigCache.requestCacheUpdate()
  }

  /**
   * The `mid` of a module row, or null.'

replace_once ./daemon/src/main/kotlin/org/matrix/vector/daemon/VectorDaemon.kt \
'    applyNotificationWorkaround()

    // Read this before `sendToBridge`' \
'    applyNotificationWorkaround()

    registerPackageInstallReceiver()

    // Read this before `sendToBridge`'

replace_once ./daemon/src/main/kotlin/org/matrix/vector/daemon/VectorDaemon.kt \
'  private fun clearSystemCaches() {' \
'  private fun registerPackageInstallReceiver() {
    val receiver =
        object : android.content.IIntentReceiver.Stub() {
          override fun performReceive(
              intent: Intent?,
              resultCode: Int,
              data: String?,
              extras: Bundle?,
              ordered: Boolean,
              sticky: Boolean,
              sendingUser: Int
          ) {
            if (intent?.action != Intent.ACTION_PACKAGE_ADDED) return
            val pkg = intent.data?.schemeSpecificPart ?: return
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            val userId = intent.getIntExtra("android.intent.extra.user_handle", sendingUser)
            scope.launch {
              runCatching { ModuleDatabase.appendAutoIncludedPackage(pkg, userId) }
                  .onFailure { Log.w(TAG, "Auto-include of $pkg for user $userId failed", it) }
            }
          }
        }
    val filter =
        android.content.IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
    val registered =
        activityManager?.registerReceiverCompat(
            receiver = receiver,
            filter = filter,
            requiredPermission = null,
            userId = -1,
            flags = 0,
        )
    if (registered == null) {
      Log.w(TAG, "Package install receiver was not registered; auto-include is inert")
    } else {
      Log.i(TAG, "Watching for newly installed packages")
    }
  }

  private fun clearSystemCaches() {'

ensure_import ./daemon/src/main/kotlin/org/matrix/vector/daemon/VectorDaemon.kt \
'import android.content.Intent'
ensure_import ./daemon/src/main/kotlin/org/matrix/vector/daemon/VectorDaemon.kt \
'import android.os.Bundle'
ensure_import ./daemon/src/main/kotlin/org/matrix/vector/daemon/VectorDaemon.kt \
'import org.matrix.vector.daemon.data.ModuleDatabase'
ensure_import ./daemon/src/main/kotlin/org/matrix/vector/daemon/VectorDaemon.kt \
'import org.matrix.vector.daemon.system.activityManager'
ensure_import ./daemon/src/main/kotlin/org/matrix/vector/daemon/VectorDaemon.kt \
'import org.matrix.vector.daemon.system.registerReceiverCompat'

say "All edits applied."
