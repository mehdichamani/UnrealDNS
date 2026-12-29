package io.github.mehdichamani.unrealdns;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    private static final int ACTION_HOST = 1;
    private static final int ACTION_AUTO = 2;
    private static final int ACTION_OFF = 3;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Button btnLangSystem;
    private Button btnLangEnglish;
    private Button btnLangPersian;
    private TextView tvManualCurrent;
    private EditText etManualHost;
    private Button btnApplyHost;
    private Button btnApplyAuto;
    private Button btnTurnOff;
    private boolean manualRunning = false;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        btnLangSystem = (Button) findViewById(R.id.btnLangSystem);
        btnLangEnglish = (Button) findViewById(R.id.btnLangEnglish);
        btnLangPersian = (Button) findViewById(R.id.btnLangPersian);
        tvManualCurrent = (TextView) findViewById(R.id.tvManualCurrent);
        etManualHost = (EditText) findViewById(R.id.etManualHost);
        btnApplyHost = (Button) findViewById(R.id.btnApplyHost);
        btnApplyAuto = (Button) findViewById(R.id.btnApplyAuto);
        btnTurnOff = (Button) findViewById(R.id.btnTurnOff);
        TextView tvVersion = (TextView) findViewById(R.id.tvVersion);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        findViewById(R.id.btnBranding).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, BrandingActivity.class));
            }
        });

        btnLangSystem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setLanguage(AppLocale.LANG_SYSTEM);
            }
        });
        btnLangEnglish.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setLanguage(AppLocale.LANG_EN);
            }
        });
        btnLangPersian.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setLanguage(AppLocale.LANG_FA);
            }
        });

        btnApplyHost.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyManualHost();
            }
        });
        btnApplyAuto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runManual(ACTION_AUTO, null);
            }
        });
        btnTurnOff.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runManual(ACTION_OFF, null);
            }
        });

        String prefill = null;
        String defHost = DnsState.defaultHost(this);
        if (defHost != null && !defHost.isEmpty()) {
            prefill = defHost;
        } else {
            ProviderStore.Provider first = ProviderStore.firstProvider(this);
            if (first != null) {
                prefill = first.host;
            }
        }
        if (prefill != null) {
            etManualHost.setText(prefill);
        }

        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            tvVersion.setText(getString(R.string.settings_footer, pi.versionName));
        } catch (Throwable ignored) {
            tvVersion.setText(getString(R.string.app_name));
        }

        updateLanguageButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!AppLocale.matchesCurrent(this)) {
            recreate();
            return;
        }
        updateLanguageButtons();
        updateCurrentMode();
    }

    private void setLanguage(String lang) {
        if (lang.equals(AppLocale.getPref(this))) {
            return;
        }
        AppLocale.setPref(this, lang);
        recreate();
    }

    private void updateLanguageButtons() {
        String pref = AppLocale.getPref(this);
        styleLanguageButton(btnLangSystem, AppLocale.LANG_SYSTEM.equals(pref));
        styleLanguageButton(btnLangEnglish, AppLocale.LANG_EN.equals(pref));
        styleLanguageButton(btnLangPersian, AppLocale.LANG_FA.equals(pref));
    }

    private void styleLanguageButton(Button button, boolean selected) {
        if (button == null) {
            return;
        }
        button.setBackgroundResource(selected
                ? R.drawable.bg_option_selected : R.drawable.bg_btn_secondary);
        button.setTextColor(selected
                ? getColor(R.color.accent) : getColor(R.color.text_primary));
    }

    private void updateCurrentMode() {
        if (!DnsController.hasPermission()) {
            tvManualCurrent.setText(getString(R.string.manual_current,
                    getString(R.string.manual_mode_unavailable)));
            return;
        }
        tvManualCurrent.setText(R.string.manual_current_loading);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String display;
                final String specifier;
                try {
                    String mode = DnsController.getMode();
                    specifier = DnsController.getSpecifier();
                    String m = mode == null ? "" : mode.trim();
                    String s = specifier == null ? "" : specifier.trim();
                    String part;
                    if (m.isEmpty() || "null".equals(m) || "off".equals(m)) {
                        part = getString(R.string.manual_mode_off);
                    } else if ("opportunistic".equals(m)) {
                        part = getString(R.string.manual_mode_opp);
                    } else if ("hostname".equals(m)) {
                        part = getString(R.string.manual_mode_host,
                                s.isEmpty() ? getString(R.string.value_dash) : s);
                    } else {
                        part = m;
                    }
                    display = getString(R.string.manual_current, part);
                } catch (Throwable t) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) {
                                tvManualCurrent.setText(getString(R.string.manual_current,
                                        getString(R.string.manual_mode_unavailable)));
                            }
                        }
                    });
                    return;
                }
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        tvManualCurrent.setText(display);
                        if (etManualHost.getText().toString().trim().isEmpty()
                                && specifier != null && !specifier.trim().isEmpty()) {
                            etManualHost.setText(specifier.trim());
                        }
                    }
                });
            }
        }).start();
    }

    private void applyManualHost() {
        String host = etManualHost.getText().toString().trim();
        if (host.isEmpty()) {
            toast(getString(R.string.error_host_empty));
            return;
        }
        if (!ProviderStore.isValidHost(host)) {
            toast(getString(R.string.error_host_invalid));
            return;
        }
        runManual(ACTION_HOST, host);
    }

    private void runManual(final int action, final String host) {
        if (manualRunning) {
            return;
        }
        if (!DnsController.hasPermission()) {
            toast(getString(R.string.toast_grant_first));
            return;
        }
        manualRunning = true;
        setManualButtonsEnabled(false);
        new Thread(new Runnable() {
            @Override
            public void run() {
                String success = null;
                String error = null;
                try {
                    if (action == ACTION_HOST) {
                        DnsController.turnOn(host);
                        success = SettingsActivity.this.getString(R.string.toast_manual_applied, host);
                    } else if (action == ACTION_AUTO) {
                        DnsController.turnAutomatic();
                        success = SettingsActivity.this.getString(R.string.toast_manual_auto);
                    } else {
                        DnsController.turnOff();
                        success = SettingsActivity.this.getString(R.string.toast_manual_off);
                    }
                } catch (Throwable t) {
                    error = AppLocale.message(SettingsActivity.this, t);
                }
                final String fSuccess = success;
                final String fError = error;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        manualRunning = false;
                        setManualButtonsEnabled(true);
                        if (fError != null) {
                            toast(getString(R.string.toast_manual_error, fError));
                        } else {
                            toast(fSuccess);
                        }
                        updateCurrentMode();
                    }
                });
            }
        }).start();
    }

    private void setManualButtonsEnabled(boolean enabled) {
        btnApplyHost.setEnabled(enabled);
        btnApplyAuto.setEnabled(enabled);
        btnTurnOff.setEnabled(enabled);
        btnApplyHost.setAlpha(enabled ? 1f : 0.5f);
        btnApplyAuto.setAlpha(enabled ? 1f : 0.5f);
        btnTurnOff.setAlpha(enabled ? 1f : 0.5f);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
