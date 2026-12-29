package io.github.mehdichamani.unrealdns;

import android.content.pm.PackageManager;
import android.os.ParcelFileDescriptor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

/** Reads and writes Android's Private DNS settings through Shizuku. */
public final class DnsController {

    private static final String SETTINGS = "/system/bin/settings";

    private DnsController() {
    }

    public static boolean isBinderAvailable() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasPermission() {
        try {
            return isBinderAvailable()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void requestPermission(int requestCode) throws Exception {
        if (!isBinderAvailable()) {
            throw new LocalizedException(R.string.err_shizuku_unavailable);
        }
        Shizuku.requestPermission(requestCode);
    }

    public static String getMode() throws Exception {
        return run(SETTINGS, "get", "global", "private_dns_mode");
    }

    public static String getSpecifier() throws Exception {
        return run(SETTINGS, "get", "global", "private_dns_specifier");
    }

    public static void setMode(String mode) throws Exception {
        run(SETTINGS, "put", "global", "private_dns_mode", mode);
    }

    public static void setSpecifier(String host) throws Exception {
        run(SETTINGS, "put", "global", "private_dns_specifier", host);
    }

    public static void turnOn(String host) throws Exception {
        if (host == null || host.trim().isEmpty()) {
            throw new LocalizedException(R.string.err_dns_host_empty);
        }
        setSpecifier(host.trim());
        setMode("hostname");
        String mode = getMode();
        String specifier = getSpecifier();
        if (!"hostname".equals(mode) || !host.trim().equalsIgnoreCase(specifier)) {
            throw new LocalizedException(R.string.err_not_applied, mode, specifier);
        }
    }

    public static void turnOff() throws Exception {
        setMode("off");
        String mode = getMode();
        if (!"off".equals(mode)) {
            throw new LocalizedException(R.string.err_not_applied_mode, mode);
        }
    }

    public static void turnAutomatic() throws Exception {
        setMode("opportunistic");
        String mode = getMode();
        if (!"opportunistic".equals(mode)) {
            throw new LocalizedException(R.string.err_not_applied_mode, mode);
        }
    }

    private static IShizukuService service() throws Exception {
        if (!isBinderAvailable()) {
            throw new LocalizedException(R.string.err_shizuku_unavailable);
        }
        if (!hasPermission()) {
            throw new LocalizedException(R.string.err_permission_not_granted);
        }
        IShizukuService service = IShizukuService.Stub.asInterface(Shizuku.getBinder());
        if (service == null) {
            throw new LocalizedException(R.string.err_service_unavailable);
        }
        return service;
    }

    private static String run(String... command) throws Exception {
        IShizukuService service = service();
        IRemoteProcess process = service.newProcess(command, null, null);
        if (process == null) {
            throw new LocalizedException(R.string.err_command_start);
        }

        String stdout;
        String stderr;
        try {
            InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(process.getInputStream());
            InputStream err = new ParcelFileDescriptor.AutoCloseInputStream(process.getErrorStream());
            stdout = readAll(in);
            stderr = readAll(err);
        } catch (IOException e) {
            try {
                process.destroy();
            } catch (Throwable ignored) {
            }
            throw e;
        }

        int exit = process.waitFor();
        if (exit != 0) {
            throw new LocalizedException(R.string.err_command_failed, exit, stderr.trim());
        }
        return stdout.trim();
    }

    private static String readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
            }
            return out.toString("UTF-8");
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }
}
