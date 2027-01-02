# AIDL parcelables must keep their CREATOR and Parcelable implementation.
-keep class org.matrix.vector.ipc.** implements android.os.Parcelable {
    public static final ** CREATOR;
    <fields>;
}
-keep class org.matrix.vector.ipc.PackageBrief { *; }
