package com.cadence.web;

import android.os.Looper;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.SimpleBasePlayer;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.Collections;

// Mirrors WebView audio in the same Media3 session used for native playback.
final class WebAudioPlayer extends SimpleBasePlayer {
    private MediaItem item;
    private boolean playing;
    private long position;
    private long duration = C.TIME_UNSET;

    WebAudioPlayer(MediaItem item) {
        super(Looper.getMainLooper());
        this.item = item;
    }

    void changeTrack(MediaItem next) {
        item = next;
        duration = C.TIME_UNSET;
        update(false, 0, 0);
    }

    void update(boolean active, long positionMs, long durationMs) {
        playing = active;
        position = Math.max(0, positionMs);
        if (durationMs > 0) duration = durationMs;
        invalidateState();
    }

    @Override protected State getState() {
        MediaItemData track = new MediaItemData.Builder(item.mediaId)
                .setMediaItem(item)
                .setDurationUs(duration == C.TIME_UNSET ? C.TIME_UNSET : duration * 1000)
                .setIsSeekable(duration > 0)
                .build();
        return new State.Builder()
                .setAvailableCommands(new Commands.Builder().addAll(
                        COMMAND_PLAY_PAUSE, COMMAND_GET_CURRENT_MEDIA_ITEM, COMMAND_GET_TIMELINE,
                        COMMAND_GET_METADATA, COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                        COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_PREVIOUS).build())
                .setPlaylist(Collections.singletonList(track))
                .setPlaybackState(STATE_READY)
                .setPlayWhenReady(playing, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setContentPositionMs(position)
                .build();
    }

    @Override protected ListenableFuture<?> handleSetPlayWhenReady(boolean ready) {
        MainActivity activity = MainActivity.getInstance();
        if (activity != null) activity.handleMediaControl(ready
                ? CadenceMediaService.ACTION_PLAY : CadenceMediaService.ACTION_PAUSE);
        playing = ready;
        return Futures.immediateVoidFuture();
    }

    @Override protected ListenableFuture<?> handleSeek(int index, long timeMs, int command) {
        MainActivity activity = MainActivity.getInstance();
        if (activity != null) {
            if (command == COMMAND_SEEK_TO_NEXT) activity.handleMediaControl(CadenceMediaService.ACTION_NEXT);
            else if (command == COMMAND_SEEK_TO_PREVIOUS) activity.handleMediaControl(CadenceMediaService.ACTION_PREV);
            else if (timeMs >= 0) {
                position = timeMs;
                activity.handleWebSeek(timeMs);
            }
        }
        return Futures.immediateVoidFuture();
    }
}
