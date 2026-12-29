package io.github.mehdichamani.unrealdns;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

/** Shows the developer and project links inside the app. */
public class BrandingActivity extends Activity {

    private static final String GITHUB_URL = "https://github.com/mehdichamani";
    private static final String REPO_URL = "https://github.com/mehdichamani/UnrealDNS";

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_branding);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.rowGithub).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(GITHUB_URL);
            }
        });
        findViewById(R.id.rowRepo).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(REPO_URL);
            }
        });

        TextView tvVersion = (TextView) findViewById(R.id.tvBrandingVersion);
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            tvVersion.setText(getString(R.string.branding_version, pi.versionName));
        } catch (Throwable ignored) {
            tvVersion.setText(R.string.app_name);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!AppLocale.matchesCurrent(this)) {
            recreate();
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.branding_open_failed, Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.branding_open_failed, Toast.LENGTH_SHORT).show();
        }
    }
}
