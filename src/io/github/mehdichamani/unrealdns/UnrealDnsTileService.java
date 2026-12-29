package io.github.mehdichamani.unrealdns;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

import java.lang.reflect.Method;

public class UnrealDnsTileService extends TileService {

    private static final String TAG = "UnrealDNS";
    private static volatile boolean operationInProgress = false;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLocale.wrap(base));
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        if (DnsState.STATE_APPLYING.equals(DnsState.state(this)) && !operationInProgress) {
            DnsState.setState(this, DnsState.STATE_ERROR, "");
        }
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();

        if (operationInProgress || DnsState.STATE_APPLYING.equals(DnsState.state(this))) {
            return;
        }
        operationInProgress = true;
        DnsState.setState(this, DnsState.STATE_APPLYING, "");
        updateTile();

        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String resultState;
                String resultProvider;
                try {
                    String mode = DnsController.getMode();
                    if ("off".equals(mode) || "null".equals(mode) || mode == null || mode.isEmpty()) {
                        String host = DnsState.defaultHost(app);
                        if (host == null || host.isEmpty()) {
                            throw new LocalizedException(R.string.tile_no_default);
                        }
                        DnsController.turnOn(host);
                        resultState = DnsState.STATE_ON;
                        resultProvider = DnsState.providerNameForHost(app, host);
                    } else {
                        DnsController.turnOff();
                        resultState = DnsState.STATE_OFF;
                        resultProvider = "off";
                    }
                } catch (Throwable t) {
                    Log.e(TAG, "DNS toggle failed", t);
                    resultState = DnsState.STATE_ERROR;
                    resultProvider = "";
                }
                finishOperation(app, resultState, resultProvider);
            }
        }).start();
    }

    private void finishOperation(final Context app, final String state, final String provider) {
        DnsState.setState(app, state, provider);
        operationInProgress = false;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                updateTile();
            }
        });
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }

        String state = DnsState.state(this);
        String provider = DnsState.provider(this);

        String subtitle;
        int tileState;

        if (DnsState.STATE_OFF.equals(state)) {
            subtitle = getString(R.string.tile_off);
            tileState = Tile.STATE_INACTIVE;
        } else if (DnsState.STATE_ON.equals(state)) {
            if (provider != null && !provider.isEmpty() && !"off".equals(provider)) {
                if ("opportunistic".equals(provider)) {
                    subtitle = getString(R.string.tile_on);
                } else {
                    subtitle = getString(R.string.tile_on_provider, provider);
                }
            } else {
                subtitle = getString(R.string.tile_on);
            }
            tileState = Tile.STATE_ACTIVE;
        } else if (DnsState.STATE_APPLYING.equals(state)) {
            subtitle = getString(R.string.tile_applying);
            tileState = Tile.STATE_INACTIVE;
        } else if (DnsState.STATE_ERROR.equals(state)) {
            subtitle = getString(R.string.tile_error);
            tileState = Tile.STATE_INACTIVE;
        } else {
            subtitle = getString(R.string.tile_checking);
            tileState = Tile.STATE_INACTIVE;
        }

        tile.setLabel(getString(R.string.tile_label));
        setSubtitle(tile, subtitle);
        tile.setState(tileState);
        tile.updateTile();
    }

    private static void setSubtitle(Tile tile, String subtitle) {
        if (Build.VERSION.SDK_INT < 29) {
            return;
        }
        try {
            Method m = Tile.class.getMethod("setSubtitle", CharSequence.class);
            m.invoke(tile, subtitle);
        } catch (Throwable ignored) {
        }
    }
}
