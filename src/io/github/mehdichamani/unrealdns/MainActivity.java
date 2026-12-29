package io.github.mehdichamani.unrealdns;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private static final int REQ_PERMISSION = 1001;
    private static final int REQ_IMPORT = 1002;
    private static final int REQ_EXPORT = 1003;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ExecutorService executor;

    private TextView tvDnsPill;
    private TextView tvDnsTitle;
    private TextView tvDnsSubtitle;
    private TextView tvDnsActionHint;
    private TextView tvPing;
    private TextView tvCert;
    private TextView tvTestDetail;
    private View btnPower;
    private View btnRefresh;
    private View btnSettings;
    private View btnCheckAll;
    private TextView tvCheckAll;
    private View viewShizukuDot;
    private TextView tvShizukuStatus;
    private TextView tvShizukuHint;
    private TextView tvProviderCount;
    private Button btnPermission;
    private View emptyState;
    private ViewGroup containerProviders;

    private List<ProviderStore.Provider> providers = new ArrayList<ProviderStore.Provider>();
    private final Map<String, ConnectionTester.CheckResult> checkResults =
            new HashMap<String, ConnectionTester.CheckResult>();
    private final Set<String> pendingHosts = new HashSet<String>();

    private boolean toggling = false;
    private boolean refreshing = false;
    private boolean checkingAll = false;
    private int defaultGen = 0;
    private int topGen = 0;
    private int toggleGen = 0;

    private ConnectionTester.CheckResult topResult;
    private String topResultHost;
    private boolean topChecking = false;

    private final Shizuku.OnBinderReceivedListener binderReceivedListener =
            new Shizuku.OnBinderReceivedListener() {
                @Override
                public void onBinderReceived() {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) {
                                updateStatus();
                            }
                        }
                    });
                }
            };

    private final Shizuku.OnBinderDeadListener binderDeadListener =
            new Shizuku.OnBinderDeadListener() {
                @Override
                public void onBinderDead() {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) {
                                updateStatus();
                            }
                        }
                    });
                }
            };

    private final Shizuku.OnRequestPermissionResultListener permissionResultListener =
            new Shizuku.OnRequestPermissionResultListener() {
                @Override
                public void onRequestPermissionResult(final int requestCode, final int grantResult) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (requestCode != REQ_PERMISSION) {
                                return;
                            }
                            updateStatus();
                            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                                toast(getString(R.string.toast_perm_granted));
                                refreshFromDevice(true);
                            } else {
                                toast(getString(R.string.toast_perm_denied));
                            }
                        }
                    });
                }
            };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        executor = Executors.newFixedThreadPool(4);
        setContentView(R.layout.activity_main);
        bindViews();
        providers = ProviderStore.loadProviders(this);
        ensureDefaultOnLoad();
        registerShizukuListeners();
        renderAll();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!AppLocale.matchesCurrent(this)) {
            recreate();
            return;
        }
        if (providers.isEmpty()) {
            providers = ProviderStore.loadProviders(this);
            ensureDefaultOnLoad();
        }
        renderAll();
        if (DnsController.hasPermission()) {
            refreshFromDevice(false);
        }
    }

    @Override
    protected void onDestroy() {
        unregisterShizukuListeners();
        if (executor != null) {
            executor.shutdownNow();
        }
        super.onDestroy();
    }

    private void registerShizukuListeners() {
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener);
            Shizuku.addBinderDeadListener(binderDeadListener);
            Shizuku.addRequestPermissionResultListener(permissionResultListener);
        } catch (Throwable ignored) {
        }
    }

    private void unregisterShizukuListeners() {
        try {
            Shizuku.removeBinderReceivedListener(binderReceivedListener);
            Shizuku.removeBinderDeadListener(binderDeadListener);
            Shizuku.removeRequestPermissionResultListener(permissionResultListener);
        } catch (Throwable ignored) {
        }
    }

    private void ensureDefaultOnLoad() {
        String saved = DnsState.defaultHostRaw(this);
        if (saved == null) {
            if (!providers.isEmpty()) {
                DnsState.setDefaultHost(this, providers.get(0).host);
            }
        } else if (!saved.isEmpty() && findProviderByHost(saved) == null) {
            DnsState.setDefaultHost(this, "");
        }
    }

    private void bindViews() {
        tvDnsPill = (TextView) findViewById(R.id.tvDnsPill);
        tvDnsTitle = (TextView) findViewById(R.id.tvDnsTitle);
        tvDnsSubtitle = (TextView) findViewById(R.id.tvDnsSubtitle);
        tvDnsActionHint = (TextView) findViewById(R.id.tvDnsActionHint);
        tvPing = (TextView) findViewById(R.id.tvPing);
        tvCert = (TextView) findViewById(R.id.tvCert);
        tvTestDetail = (TextView) findViewById(R.id.tvTestDetail);
        btnPower = findViewById(R.id.btnPower);
        btnRefresh = findViewById(R.id.btnRefresh);
        btnSettings = findViewById(R.id.btnSettings);
        btnCheckAll = findViewById(R.id.btnCheckAll);
        tvCheckAll = (TextView) findViewById(R.id.tvCheckAll);
        viewShizukuDot = findViewById(R.id.viewShizukuDot);
        tvShizukuStatus = (TextView) findViewById(R.id.tvShizukuStatus);
        tvShizukuHint = (TextView) findViewById(R.id.tvShizukuHint);
        btnPermission = (Button) findViewById(R.id.btnPermission);
        tvProviderCount = (TextView) findViewById(R.id.tvProviderCount);
        emptyState = findViewById(R.id.emptyState);
        containerProviders = (ViewGroup) findViewById(R.id.containerProviders);

        btnPower.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePrivateDns();
            }
        });
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshFromDevice(true);
            }
        });
        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        btnCheckAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkAllProviders();
            }
        });
        btnPermission.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestShizukuPermission();
            }
        });
        findViewById(R.id.btnAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showProviderDialog(-1);
            }
        });
        findViewById(R.id.btnImport).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startImport();
            }
        });
        findViewById(R.id.btnExport).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startExport();
            }
        });
    }

    private void renderAll() {
        updateStatus();
        renderProviders();
        updateConnectionUi();
    }

    private void tintDot(View view, int color) {
        view.setBackgroundTintList(ColorStateList.valueOf(color));
    }

    private void setPill(String text, int backgroundRes, int textColor) {
        tvDnsPill.setText(text);
        tvDnsPill.setBackgroundResource(backgroundRes);
        tvDnsPill.setTextColor(textColor);
    }

    private void updateStatus() {
        int orange = getColor(R.color.accent);
        int blue = getColor(R.color.blue);
        int danger = getColor(R.color.danger);
        int warning = getColor(R.color.warning);
        int muted = getColor(R.color.text_muted);
        int secondary = getColor(R.color.text_secondary);

        boolean binder = DnsController.isBinderAvailable();
        boolean granted = binder && DnsController.hasPermission();
        if (!binder) {
            tvShizukuStatus.setText(R.string.shizuku_not_running);
            tvShizukuHint.setText(R.string.shizuku_not_running_hint);
            tintDot(viewShizukuDot, danger);
            btnPermission.setVisibility(View.VISIBLE);
            btnPermission.setText(R.string.shizuku_retry);
            btnPermission.setEnabled(true);
        } else if (!granted) {
            tvShizukuStatus.setText(R.string.shizuku_available_perm);
            tvShizukuHint.setText(R.string.shizuku_available_perm_hint);
            tintDot(viewShizukuDot, warning);
            btnPermission.setVisibility(View.VISIBLE);
            btnPermission.setText(R.string.shizuku_grant);
            btnPermission.setEnabled(true);
        } else {
            tvShizukuStatus.setText(R.string.shizuku_connected);
            tvShizukuHint.setText(R.string.shizuku_connected_hint);
            tintDot(viewShizukuDot, blue);
            btnPermission.setVisibility(View.GONE);
        }

        String state = DnsState.state(this);
        String provider = DnsState.provider(this);
        boolean applying = DnsState.STATE_APPLYING.equals(state);
        boolean on = DnsState.STATE_ON.equals(state);
        boolean opportunistic = on && "opportunistic".equals(provider);

        if (DnsState.STATE_OFF.equals(state)) {
            setPill(getString(R.string.pill_off), R.drawable.bg_chip_neutral, secondary);
            tvDnsTitle.setText(R.string.state_off);
            tvDnsSubtitle.setText(R.string.state_off_subtitle);
            tvDnsActionHint.setText(R.string.tap_to_turn_on);
            tintPower(false);
        } else if (on) {
            setPill(getString(R.string.pill_active), R.drawable.bg_chip_active, orange);
            String title = provider == null || provider.isEmpty() || "off".equals(provider)
                    ? getString(R.string.state_on)
                    : (opportunistic ? getString(R.string.state_on) : provider);
            tvDnsTitle.setText(title);
            if (opportunistic) {
                tvDnsSubtitle.setText(R.string.state_automatic_subtitle);
            } else {
                String host = hostForProviderLabel(provider);
                tvDnsSubtitle.setText(host != null
                        ? getString(R.string.state_on_subtitle, host)
                        : getString(R.string.state_on_generic));
            }
            tvDnsActionHint.setText(R.string.tap_to_turn_off);
            tintPower(true);
        } else if (applying) {
            setPill(getString(R.string.pill_applying), R.drawable.bg_chip_primary, blue);
            tvDnsTitle.setText(R.string.state_applying);
            tvDnsSubtitle.setText(R.string.state_applying_subtitle);
            tvDnsActionHint.setText("");
            tintPower(false);
        } else if (DnsState.STATE_ERROR.equals(state)) {
            setPill(getString(R.string.pill_error), R.drawable.bg_chip_danger, danger);
            tvDnsTitle.setText(R.string.state_error);
            tvDnsSubtitle.setText(R.string.state_error_subtitle);
            tvDnsActionHint.setText(R.string.tap_to_turn_on);
            tintPower(false);
        } else {
            setPill(getString(R.string.pill_unknown), R.drawable.bg_chip_neutral, secondary);
            tvDnsTitle.setText(R.string.state_unknown);
            tvDnsSubtitle.setText(R.string.state_unknown_subtitle);
            tvDnsActionHint.setText(R.string.tap_to_turn_on);
            tintPower(false);
        }

        if (btnPower != null) {
            boolean enabled = !toggling && !applying;
            btnPower.setEnabled(enabled);
            btnPower.setAlpha(enabled ? 1f : 0.6f);
        }

        tvProviderCount.setText(String.valueOf(providers.size()));
        updateCheckAllButton();
        updateConnectionUi();
    }

    private void tintPower(boolean on) {
        if (btnPower != null) {
            btnPower.setBackgroundResource(on ? R.drawable.bg_power_on : R.drawable.bg_power_off);
        }
    }

    private void updateCheckAllButton() {
        if (btnCheckAll == null) {
            return;
        }
        boolean enabled = !checkingAll && !providers.isEmpty();
        btnCheckAll.setEnabled(enabled);
        btnCheckAll.setAlpha(enabled ? 1f : 0.5f);
        tvCheckAll.setText(checkingAll ? R.string.checking : R.string.check_all);
    }

    private void updateConnectionUi() {
        if (tvPing == null) {
            return;
        }
        int secondary = getColor(R.color.text_secondary);
        int success = getColor(R.color.success);
        int danger = getColor(R.color.danger);
        int blue = getColor(R.color.blue);
        int orange = getColor(R.color.accent);

        String state = DnsState.state(this);
        boolean on = DnsState.STATE_ON.equals(state);
        String providerLabel = DnsState.provider(this);
        boolean automatic = on && "opportunistic".equals(providerLabel);
        String host = on ? activeHost() : null;

        ProviderStore.Provider def = getDefaultProvider();
        String defLine = def != null
                ? getString(R.string.test_target, def.name, def.host)
                : getString(R.string.no_default);
        tvTestDetail.setText(defLine);
        tvTestDetail.setTextColor(secondary);

        if (topChecking) {
            tvPing.setText(R.string.testing);
            tvPing.setTextColor(secondary);
            tvCert.setText(R.string.value_dash);
            tvCert.setTextColor(secondary);
            return;
        }
        if (!on) {
            tvPing.setText(R.string.value_dash);
            tvPing.setTextColor(secondary);
            tvCert.setText(R.string.value_dash);
            tvCert.setTextColor(secondary);
            return;
        }
        if (automatic) {
            tvPing.setText(R.string.value_dash);
            tvPing.setTextColor(secondary);
            tvCert.setText(R.string.cert_auto);
            tvCert.setTextColor(blue);
            return;
        }
        if (topResult != null && host != null && host.equals(topResultHost)) {
            ConnectionTester.CheckResult r = topResult;
            if (r.errorType == ConnectionTester.ERROR_NONE && r.certValid) {
                tvPing.setText(getString(R.string.ping_ms, r.latencyMs));
                tvPing.setTextColor(success);
                if (r.daysLeft >= 0) {
                    tvCert.setText(getString(R.string.cert_valid_days, r.daysLeft));
                } else {
                    tvCert.setText(R.string.cert_state_unknown);
                }
                tvCert.setTextColor(success);
            } else {
                if (r.latencyMs >= 0) {
                    tvPing.setText(getString(R.string.ping_ms, r.latencyMs));
                    tvPing.setTextColor(orange);
                } else {
                    tvPing.setText(R.string.value_dash);
                    tvPing.setTextColor(secondary);
                }
                if (r.errorType == ConnectionTester.ERROR_CERT) {
                    tvCert.setText(R.string.cert_invalid);
                    tvCert.setTextColor(danger);
                } else {
                    tvCert.setText(R.string.value_dash);
                    tvCert.setTextColor(secondary);
                }
                tvTestDetail.setText(getString(R.string.test_error_prefix,
                        ConnectionTester.format(this, r)));
                tvTestDetail.setTextColor(danger);
            }
            return;
        }
        if (topResult != null && r_hostMissing(host)) {
            tvTestDetail.setText(getString(R.string.test_error_prefix,
                    ConnectionTester.format(this, topResult)));
            tvTestDetail.setTextColor(danger);
        }
        tvPing.setText(R.string.value_dash);
        tvPing.setTextColor(secondary);
        tvCert.setText(R.string.value_dash);
        tvCert.setTextColor(secondary);
    }

    private boolean r_hostMissing(String host) {
        return host == null || topResultHost == null || !host.equals(topResultHost);
    }

    private ProviderStore.Provider getDefaultProvider() {
        String host = DnsState.defaultHost(this);
        if (host == null) {
            return null;
        }
        return findProviderByHost(host);
    }

    private ProviderStore.Provider findProviderByHost(String host) {
        if (host == null) {
            return null;
        }
        for (ProviderStore.Provider p : providers) {
            if (p.host.equalsIgnoreCase(host)) {
                return p;
            }
        }
        return null;
    }

    private ProviderStore.Provider findProviderByNameOrHost(String label) {
        if (label == null) {
            return null;
        }
        for (ProviderStore.Provider p : providers) {
            if (p.name.equalsIgnoreCase(label) || p.host.equalsIgnoreCase(label)) {
                return p;
            }
        }
        return null;
    }

    private String hostForProviderLabel(String label) {
        if (label == null || label.isEmpty() || "off".equals(label)
                || "opportunistic".equals(label)) {
            return null;
        }
        ProviderStore.Provider p = findProviderByNameOrHost(label);
        if (p != null) {
            return p.host;
        }
        return ProviderStore.isValidHost(label) ? label : null;
    }

    private String activeHost() {
        String label = DnsState.provider(this);
        if (label == null || label.isEmpty() || "off".equals(label)
                || "opportunistic".equals(label)) {
            return null;
        }
        ProviderStore.Provider p = findProviderByNameOrHost(label);
        if (p != null) {
            return p.host;
        }
        return ProviderStore.isValidHost(label) ? label : null;
    }

    private boolean isActiveProvider(ProviderStore.Provider p) {
        if (!DnsState.STATE_ON.equals(DnsState.state(this))) {
            return false;
        }
        String active = DnsState.provider(this);
        return active != null
                && (p.name.equalsIgnoreCase(active) || p.host.equalsIgnoreCase(active));
    }

    private void renderProviders() {
        if (containerProviders == null) {
            return;
        }
        containerProviders.removeAllViews();
        emptyState.setVisibility(providers.isEmpty() ? View.VISIBLE : View.GONE);
        tvProviderCount.setText(String.valueOf(providers.size()));

        String defaultHost = DnsState.defaultHost(this);
        LayoutInflater inflater = LayoutInflater.from(this);
        int white = Color.WHITE;
        int muted = getColor(R.color.text_muted);
        int secondary = getColor(R.color.text_secondary);
        int success = getColor(R.color.success);
        int danger = getColor(R.color.danger);
        int blue = getColor(R.color.blue);

        for (int i = 0; i < providers.size(); i++) {
            final int index = i;
            final ProviderStore.Provider p = providers.get(i);
            View row = inflater.inflate(R.layout.item_provider, containerProviders, false);

            ImageButton btnDefault = (ImageButton) row.findViewById(R.id.btnDefault);
            TextView tvName = (TextView) row.findViewById(R.id.tvName);
            TextView tvHost = (TextView) row.findViewById(R.id.tvHost);
            TextView tvActive = (TextView) row.findViewById(R.id.tvActive);
            TextView tvCheckResult = (TextView) row.findViewById(R.id.tvCheckResult);
            ImageButton btnEdit = (ImageButton) row.findViewById(R.id.btnEdit);

            tvName.setText(p.name);
            tvHost.setText(p.host);

            final boolean isDefault = defaultHost != null && p.host.equalsIgnoreCase(defaultHost);
            btnDefault.setBackgroundResource(isDefault
                    ? R.drawable.bg_check_on : R.drawable.bg_check_off);
            btnDefault.setImageTintList(ColorStateList.valueOf(isDefault ? white : muted));
            btnDefault.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onDefaultClicked(p);
                }
            });

            boolean active = isActiveProvider(p);
            if (active) {
                row.setBackgroundResource(R.drawable.bg_card_active);
                tvActive.setVisibility(View.VISIBLE);
            }

            if (pendingHosts.contains(p.host)) {
                tvCheckResult.setVisibility(View.VISIBLE);
                tvCheckResult.setText(R.string.result_checking);
                tvCheckResult.setTextColor(blue);
            } else if (checkResults.containsKey(p.host)) {
                ConnectionTester.CheckResult r = checkResults.get(p.host);
                tvCheckResult.setVisibility(View.VISIBLE);
                tvCheckResult.setText(ConnectionTester.format(this, r));
                tvCheckResult.setTextColor(r.errorType == ConnectionTester.ERROR_NONE && r.certValid
                        ? success : danger);
            } else {
                tvCheckResult.setVisibility(View.GONE);
            }

            View.OnClickListener edit = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showProviderDialog(index);
                }
            };
            btnEdit.setOnClickListener(edit);
            row.setOnClickListener(edit);

            containerProviders.addView(row);
        }
        updateCheckAllButton();
    }

    private void onDefaultClicked(final ProviderStore.Provider p) {
        final String current = DnsState.defaultHost(this);
        if (p.host.equalsIgnoreCase(current)) {
            return;
        }
        DnsState.setDefaultHost(this, p.host);
        renderAll();
        if (!DnsController.hasPermission()) {
            toast(getString(R.string.toast_default_set_off, p.name));
            return;
        }
        final int gen = ++defaultGen;
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean applied = false;
                String error = null;
                try {
                    String mode = DnsController.getMode();
                    String m = mode == null ? "" : mode.trim();
                    if (!(m.isEmpty() || "null".equals(m) || "off".equals(m))) {
                        DnsController.turnOn(p.host);
                        DnsState.syncFromDevice(app, "hostname", p.host);
                        applied = true;
                    }
                } catch (Throwable t) {
                    error = AppLocale.message(MainActivity.this, t);
                }
                final boolean fApplied = applied;
                final String fError = error;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || gen != defaultGen) {
                            return;
                        }
                        if (fError != null) {
                            renderAll();
                            toast(getString(R.string.toast_default_apply_failed, p.name, fError));
                        } else if (fApplied) {
                            renderAll();
                            toast(getString(R.string.toast_default_set_on, p.name));
                            startTopTest(p.host);
                        } else {
                            renderAll();
                            toast(getString(R.string.toast_default_set_off, p.name));
                        }
                    }
                });
            }
        }).start();
    }

    private void togglePrivateDns() {
        if (toggling) {
            return;
        }
        if (!DnsController.hasPermission()) {
            toast(getString(R.string.toast_grant_first));
            updateStatus();
            return;
        }
        toggling = true;
        final int gen = ++toggleGen;
        DnsState.setState(this, DnsState.STATE_APPLYING, "");
        renderAll();

        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean turnedOn = false;
                String host = null;
                String success = null;
                String error = null;
                try {
                    String mode = DnsController.getMode();
                    String m = mode == null ? "" : mode.trim();
                    boolean off = m.isEmpty() || "null".equals(m) || "off".equals(m);
                    if (off) {
                        host = DnsState.defaultHost(app);
                        if (host == null || host.isEmpty()) {
                            throw new LocalizedException(R.string.toast_default_required);
                        }
                        DnsController.turnOn(host);
                        DnsState.syncFromDevice(app, "hostname", host);
                        turnedOn = true;
                        String name = DnsState.providerNameForHost(app, host);
                        success = MainActivity.this.getString(R.string.toast_applied_on, name);
                    } else {
                        DnsController.turnOff();
                        DnsState.syncFromDevice(app, "off", "");
                        success = MainActivity.this.getString(R.string.toast_turned_off);
                    }
                } catch (Throwable t) {
                    error = AppLocale.message(MainActivity.this, t);
                    DnsState.setState(app, DnsState.STATE_ERROR, "");
                }
                final boolean fOn = turnedOn;
                final String fHost = host;
                final String fSuccess = success;
                final String fError = error;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != toggleGen) {
                            return;
                        }
                        toggling = false;
                        renderAll();
                        if (fError != null) {
                            toast(getString(R.string.toast_toggle_failed, fError));
                            clearTopTest();
                        } else {
                            toast(fSuccess);
                            if (fOn && fHost != null) {
                                startTopTest(fHost);
                            } else {
                                clearTopTest();
                            }
                        }
                    }
                });
            }
        }).start();
    }

    private void startTopTest(final String host) {
        if (host == null || host.isEmpty()) {
            clearTopTest();
            return;
        }
        final int gen = ++topGen;
        topChecking = true;
        topResult = null;
        topResultHost = host;
        updateConnectionUi();
        if (executor == null || executor.isShutdown()) {
            return;
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final ConnectionTester.CheckResult result = ConnectionTester.test(host);
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || gen != topGen) {
                            return;
                        }
                        topChecking = false;
                        topResult = result;
                        topResultHost = host;
                        updateConnectionUi();
                    }
                });
            }
        });
    }

    private void clearTopTest() {
        topGen++;
        topChecking = false;
        topResult = null;
        topResultHost = null;
        updateConnectionUi();
    }

    private void refreshFromDevice(final boolean announce) {
        if (!DnsController.hasPermission()) {
            if (announce) {
                toast(getString(R.string.toast_grant_first));
            }
            updateStatus();
            return;
        }
        if (refreshing) {
            return;
        }
        refreshing = true;
        btnRefresh.setEnabled(false);
        btnRefresh.setAlpha(0.5f);
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String mode = DnsController.getMode();
                    final String specifier = DnsController.getSpecifier();
                    DnsState.syncFromDevice(app, mode, specifier);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            finishRefresh();
                            if (announce) {
                                toast(getString(R.string.toast_refreshed));
                            }
                            afterSync();
                        }
                    });
                } catch (final Throwable t) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            finishRefresh();
                            if (announce) {
                                toast(getString(R.string.toast_refresh_failed,
                                        AppLocale.message(MainActivity.this, t)));
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void finishRefresh() {
        refreshing = false;
        btnRefresh.setEnabled(true);
        btnRefresh.setAlpha(1f);
        renderAll();
    }

    private void afterSync() {
        if (DnsState.STATE_ON.equals(DnsState.state(this))) {
            String host = activeHost();
            if (host != null) {
                startTopTest(host);
            } else {
                clearTopTest();
            }
        } else {
            clearTopTest();
        }
    }

    private void checkAllProviders() {
        if (checkingAll || providers.isEmpty()) {
            return;
        }
        if (executor == null || executor.isShutdown()) {
            return;
        }
        checkingAll = true;
        final List<ProviderStore.Provider> snapshot =
                new ArrayList<ProviderStore.Provider>(providers);
        pendingHosts.clear();
        checkResults.clear();
        for (ProviderStore.Provider p : snapshot) {
            pendingHosts.add(p.host);
        }
        updateCheckAllButton();
        renderProviders();

        final int total = snapshot.size();
        final int[] remaining = new int[]{total};
        for (final ProviderStore.Provider p : snapshot) {
            executor.execute(new Runnable() {
                @Override
                public void run() {
                    final ConnectionTester.CheckResult result = ConnectionTester.test(p.host);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            pendingHosts.remove(p.host);
                            checkResults.put(p.host, result);
                            remaining[0]--;
                            if (remaining[0] <= 0) {
                                checkingAll = false;
                                updateCheckAllButton();
                                toast(getString(R.string.toast_check_done, total));
                            }
                            renderProviders();
                        }
                    });
                }
            });
        }
    }

    private void requestShizukuPermission() {
        if (!DnsController.isBinderAvailable()) {
            toast(getString(R.string.toast_shizuku_not_running));
            updateStatus();
            return;
        }
        if (DnsController.hasPermission()) {
            toast(getString(R.string.toast_shizuku_already));
            updateStatus();
            return;
        }
        try {
            DnsController.requestPermission(REQ_PERMISSION);
        } catch (Throwable t) {
            toast(getString(R.string.toast_perm_failed, AppLocale.message(this, t)));
        }
    }

    private void showProviderDialog(final int index) {
        final boolean isEdit = index >= 0 && index < providers.size();
        final ProviderStore.Provider original = isEdit ? providers.get(index) : null;

        final Dialog dialog = new Dialog(this, R.style.AppDialogTheme);
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_provider, null);
        dialog.setContentView(content);

        final TextView tvError = (TextView) content.findViewById(R.id.tvError);
        final EditText etName = (EditText) content.findViewById(R.id.etName);
        final EditText etHost = (EditText) content.findViewById(R.id.etHost);
        Button btnDelete = (Button) content.findViewById(R.id.btnDelete);
        Button btnCancel = (Button) content.findViewById(R.id.btnCancel);
        Button btnSave = (Button) content.findViewById(R.id.btnSave);

        ((TextView) content.findViewById(R.id.tvDialogTitle))
                .setText(isEdit ? R.string.dialog_edit_title : R.string.dialog_add_title);
        ((TextView) content.findViewById(R.id.tvDialogSubtitle))
                .setText(isEdit ? R.string.dialog_edit_subtitle : R.string.dialog_add_subtitle);

        if (original != null) {
            etName.setText(original.name);
            etHost.setText(original.host);
            etName.setSelection(etName.getText().length());
        }

        final Runnable saveAction = new Runnable() {
            @Override
            public void run() {
                String name = etName.getText().toString().trim();
                String host = etHost.getText().toString().trim();
                String error = validateProvider(name, host, isEdit ? index : -1);
                if (error != null) {
                    tvError.setText(error);
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }
                if (isEdit) {
                    String oldHost = original.host;
                    String defaultHost = DnsState.defaultHost(MainActivity.this);
                    if (oldHost.equalsIgnoreCase(defaultHost)) {
                        DnsState.setDefaultHost(MainActivity.this, host);
                    }
                    if (!oldHost.equalsIgnoreCase(host)) {
                        checkResults.remove(oldHost);
                    }
                    providers.get(index).name = name;
                    providers.get(index).host = host;
                } else {
                    providers.add(new ProviderStore.Provider(name, host));
                    if (DnsState.defaultHost(MainActivity.this) == null) {
                        DnsState.setDefaultHost(MainActivity.this, host);
                    }
                }
                ProviderStore.saveProviders(MainActivity.this, providers);
                renderAll();
                dialog.dismiss();
                toast(getString(isEdit ? R.string.toast_provider_updated
                        : R.string.toast_provider_added));
            }
        };

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveAction.run();
            }
        });
        etHost.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    saveAction.run();
                    return true;
                }
                return false;
            }
        });

        if (isEdit) {
            btnDelete.setVisibility(View.VISIBLE);
            btnDelete.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    confirmDelete(index);
                }
            });
        }

        dialog.show();
        applyDialogWindow(dialog);
        etName.requestFocus();
    }

    private void confirmDelete(final int index) {
        if (index < 0 || index >= providers.size()) {
            return;
        }
        final ProviderStore.Provider p = providers.get(index);
        showConfirmDialog(
                getString(R.string.delete_title),
                getString(R.string.delete_message, p.name, p.host),
                getString(R.string.btn_delete),
                true,
                new Runnable() {
                    @Override
                    public void run() {
                        if (index >= 0 && index < providers.size()) {
                            ProviderStore.Provider removed = providers.remove(index);
                            checkResults.remove(removed.host);
                            pendingHosts.remove(removed.host);
                            String def = DnsState.defaultHost(MainActivity.this);
                            if (def != null && def.equalsIgnoreCase(removed.host)) {
                                DnsState.setDefaultHost(MainActivity.this, "");
                            }
                            ProviderStore.saveProviders(MainActivity.this, providers);
                            renderAll();
                            toast(getString(R.string.toast_provider_deleted));
                        }
                    }
                });
    }

    private void showConfirmDialog(String title, String message, String okText,
                                   boolean danger, final Runnable onConfirm) {
        final Dialog dialog = new Dialog(this, R.style.AppDialogTheme);
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_confirm, null);
        dialog.setContentView(content);

        ((TextView) content.findViewById(R.id.tvConfirmTitle)).setText(title);
        ((TextView) content.findViewById(R.id.tvConfirmMessage)).setText(message);
        Button btnCancel = (Button) content.findViewById(R.id.btnConfirmCancel);
        final Button btnOk = (Button) content.findViewById(R.id.btnConfirmOk);
        btnOk.setText(okText);

        if (danger) {
            btnOk.setBackgroundResource(R.drawable.bg_btn_danger);
            btnOk.setTextColor(getColor(R.color.danger));
        }

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnOk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                onConfirm.run();
            }
        });

        dialog.show();
        applyDialogWindow(dialog);
    }

    private void applyDialogWindow(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window == null) {
            return;
        }
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.92f);
        window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private String validateProvider(String name, String host, int ignoreIndex) {
        if (name.isEmpty()) {
            return getString(R.string.error_name_empty);
        }
        if (host.isEmpty()) {
            return getString(R.string.error_host_empty);
        }
        if (!ProviderStore.isValidHost(host)) {
            return getString(R.string.error_host_invalid);
        }
        String nameLower = name.toLowerCase(Locale.US);
        String hostLower = host.toLowerCase(Locale.US);
        for (int i = 0; i < providers.size(); i++) {
            if (i == ignoreIndex) {
                continue;
            }
            ProviderStore.Provider p = providers.get(i);
            if (p.name.toLowerCase(Locale.US).equals(nameLower)) {
                return getString(R.string.error_name_duplicate, name);
            }
            if (p.host.toLowerCase(Locale.US).equals(hostLower)) {
                return getString(R.string.error_host_duplicate, host);
            }
        }
        return null;
    }

    private void startImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        try {
            startActivityForResult(intent, REQ_IMPORT);
        } catch (Throwable t) {
            toast(getString(R.string.toast_picker_failed, AppLocale.message(this, t)));
        }
    }

    private void startExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "tdns-providers.json");
        try {
            startActivityForResult(intent, REQ_EXPORT);
        } catch (Throwable t) {
            toast(getString(R.string.toast_picker_failed, AppLocale.message(this, t)));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            exportTo(uri);
        } else if (requestCode == REQ_IMPORT) {
            importFrom(uri);
        }
    }

    private void exportTo(Uri uri) {
        try {
            String json = ProviderStore.toJson(providers);
            OutputStream out = getContentResolver().openOutputStream(uri, "wt");
            if (out == null) {
                throw new IOException(getString(R.string.file_open_write_failed));
            }
            try {
                out.write(json.getBytes("UTF-8"));
                out.flush();
            } finally {
                out.close();
            }
            toast(getString(R.string.toast_exported));
        } catch (Throwable t) {
            toast(getString(R.string.toast_export_failed, AppLocale.message(this, t)));
        }
    }

    private void importFrom(Uri uri) {
        try {
            String text = readText(uri);
            final List<ProviderStore.Provider> imported = ProviderStore.parseJson(this, text);
            String message = imported.size() == 1
                    ? getString(R.string.replace_message_one)
                    : getString(R.string.replace_message_many, imported.size());
            showConfirmDialog(
                    getString(R.string.replace_title),
                    message,
                    getString(R.string.btn_replace),
                    false,
                    new Runnable() {
                        @Override
                        public void run() {
                            providers = new ArrayList<ProviderStore.Provider>(imported);
                            ProviderStore.saveProviders(MainActivity.this, providers);
                            checkResults.clear();
                            pendingHosts.clear();
                            String def = DnsState.defaultHost(MainActivity.this);
                            if (def == null || findProviderByHost(def) == null) {
                                DnsState.setDefaultHost(MainActivity.this,
                                        providers.isEmpty() ? "" : providers.get(0).host);
                            }
                            renderAll();
                            if (DnsController.hasPermission()) {
                                refreshFromDevice(false);
                            }
                            toast(getString(R.string.toast_import_replaced));
                        }
                    });
        } catch (Throwable t) {
            toast(getString(R.string.toast_import_failed, AppLocale.message(this, t)));
        }
    }

    private String readText(Uri uri) throws IOException {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new IOException(getString(R.string.file_open_failed));
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        try {
            char[] buffer = new char[4096];
            int n;
            while ((n = reader.read(buffer)) != -1) {
                sb.append(buffer, 0, n);
                if (sb.length() > 2 * 1024 * 1024) {
                    throw new IOException(getString(R.string.file_too_large));
                }
            }
        } finally {
            reader.close();
        }
        return sb.toString();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
