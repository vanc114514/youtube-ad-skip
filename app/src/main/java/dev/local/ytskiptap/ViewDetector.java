package dev.local.ytskiptap;

import android.content.res.Resources;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

final class ViewDetector extends SkipDetector<View> {
    private static final String[] SKIP_NAMES = {
        "modern_skip_ad_text", "skip_ad_button_text", "skip_ad_button",
        "modern_skip_ad_button", "modern_skip_ad", "skip_ad_button_container",
        "skip_ads_button", "skip_ads_button_text"
    };
    private final int[] ids = new int[SKIP_NAMES.length];
    private final Rect bounds = new Rect();
    private final float density;

    ViewDetector(Resources resources) {
        density = resources.getDisplayMetrics().density;
        for (int i = 0; i < ids.length; i++) {
            ids[i] = resources.getIdentifier(SKIP_NAMES[i], "id", Entry.YOUTUBE);
        }
    }

    @Override boolean skipId(View v) {
        int id = v.getId();
        if (id == View.NO_ID || id == 0) return false;
        for (int known : ids) if (id == known) return true;
        return false;
    }

    @Override int childCount(View v) {
        return v instanceof ViewGroup ? ((ViewGroup) v).getChildCount() : 0;
    }
    @Override View child(View v, int i) { return ((ViewGroup) v).getChildAt(i); }
    @Override boolean visible(View v) {
        return v.getVisibility() == View.VISIBLE && v.getAlpha() > 0.05f;
    }
    @Override boolean enabled(View v) { return v.isEnabled(); }
    @Override boolean clickable(View v) { return v.isClickable(); }
    @Override boolean button(View v) { return v instanceof Button; }
    @Override CharSequence text(View v) {
        return v instanceof TextView ? ((TextView) v).getText() : null;
    }
    @Override CharSequence description(View v) { return v.getContentDescription(); }
    @Override boolean onScreen(View v) {
        return v.isAttachedToWindow() && v.isShown() && v.getGlobalVisibleRect(bounds)
                && bounds.width() >= v.getWidth() / 2 && bounds.height() >= v.getHeight() / 2;
    }
    @Override boolean compact(View v) {
        return v.getWidth() <= 320 * density && v.getHeight() <= 112 * density;
    }
    @Override boolean click(View v) { return v.performClick(); }
}
