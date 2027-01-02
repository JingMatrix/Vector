package org.matrix.vector.ipc;

/**
 * A package as the manager sees it, stripped to what it actually reads.
 *
 * Replaces PackageInfo on the Binder boundary. A full PackageInfo over Binder is tens of
 * kilobytes - ApplicationInfo with its dozens of string fields, Signature[], and the component
 * arrays - and several hundred of them in one transaction push the daemon past its 256 MB heap
 * and OutOfMemoryError is thrown inside Parcel.maybeWriteSquashed, from ApplicationInfo.writeToParcel.
 *
 * Only the fields the manager reads survive here. The daemon keeps the full PackageInfo for its
 * own use (module detection, ConfigCache, filterNoProcess).
 */
parcelable PackageBrief {
    String packageName;
    int uid;
    int flags;
    int category;
    String sourceDir;
    List<String> splitSourceDirs;
    String label;
    long versionCode;
    String versionName;
    long lastUpdateTime;
    long firstInstallTime;
}
