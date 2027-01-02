package android.content;

import android.content.pm.PackageManager;
import android.os.IBinder;

public class Context {
    public IBinder getActivityToken() {
        throw new UnsupportedOperationException("STUB");
    }

    public PackageManager getPackageManager() {
        throw new UnsupportedOperationException("STUB");
    }
}
