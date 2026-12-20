package com.cadence.web;

import android.content.Context;
import android.util.AttributeSet;
import com.getcapacitor.CapacitorWebView;

public final class PlaybackWebView extends CapacitorWebView {
    public PlaybackWebView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        // Chromium suspends embedded media when the activity window is hidden.
        // Keep the renderer active only while it supplies the media session.
        if (visibility != VISIBLE && CadenceMediaService.usesWebAudio()) return;
        super.onWindowVisibilityChanged(visibility);
    }
}
