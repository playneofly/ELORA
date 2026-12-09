package org.telegram.messenger;

import android.content.pm.PackageInstaller;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import java.io.File;

public class EloraInstallReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmation = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirmation != null) {
                confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(confirmation);
            }
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            new File(context.getCacheDir(), "elora-update.apk").delete();
            Toast.makeText(context, "ELORA با موفقیت به‌روزرسانی شد.", Toast.LENGTH_LONG).show();
        } else {
            String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            android.util.Log.w("ELORA-UPDATE", "Installer status " + status + ": " + message);
            Toast.makeText(context, "نصب کامل نشد؛ فایل دانلودشده برای تلاش دوباره نگه داشته شد.", Toast.LENGTH_LONG).show();
        }
    }
}
