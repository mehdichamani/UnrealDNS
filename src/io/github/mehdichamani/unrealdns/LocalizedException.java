package io.github.mehdichamani.unrealdns;

import android.content.Context;

/** Exception carrying a string resource id so errors can be shown in the active language. */
public class LocalizedException extends Exception {

    public final int messageRes;
    public final Object[] args;

    public LocalizedException(int messageRes, Object... args) {
        super("res:" + messageRes);
        this.messageRes = messageRes;
        this.args = args;
    }

    public String localized(Context context) {
        if (args == null || args.length == 0) {
            return context.getString(messageRes);
        }
        return context.getString(messageRes, args);
    }
}
