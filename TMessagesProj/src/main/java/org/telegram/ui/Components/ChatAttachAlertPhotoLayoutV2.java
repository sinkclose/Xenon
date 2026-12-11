package org.telegram.ui.Components;

import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.MediaStore;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MediaPickerGalleryLoader;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.utils.gallery.GallerySnapshot;

/**
 * V2 owns its gallery snapshots and query lifecycle. Editing, selection, camera and sending
 * use the shared attachment UI so that both implementations have the same capabilities.
 * Snapshots (partial first, then complete) are fed into the base layout's gallery pipeline.
 */
public class ChatAttachAlertPhotoLayoutV2 extends ChatAttachAlertPhotoLayout {
    private final Context applicationContext;
    private CancellationSignal query;
    private boolean inFlight;
    private boolean dirty = true;
    private boolean destroyed;
    private boolean observingGallery;
    private int permissions = -1;
    private boolean refreshScheduled;

    private final Runnable refresh = () -> {
        refreshScheduled = false;
        loadGalleryPhotos();
    };

    private final ContentObserver galleryObserver = new ContentObserver(ApplicationLoader.applicationHandler) {
        @Override
        public void onChange(boolean selfChange, Uri uri) {
            invalidateGallery();
        }

        @Override
        public void onChange(boolean selfChange) {
            invalidateGallery();
        }
    };

    public ChatAttachAlertPhotoLayoutV2(ChatAttachAlert alert, Context context, boolean forceDarkTheme, boolean needCamera, Theme.ResourcesProvider resourcesProvider) {
        super(alert, context, forceDarkTheme, needCamera, resourcesProvider, true);
        applicationContext = context.getApplicationContext();
        gridView.setItemViewCacheSize(12);
        gridView.getRecycledViewPool().setMaxRecycledViews(0, 18);
        try {
            applicationContext.getContentResolver().registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, galleryObserver);
            applicationContext.getContentResolver().registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, galleryObserver);
            observingGallery = true;
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** The global store serves the classic picker; this layout queries progressively on its own. */
    @Override
    protected boolean useGlobalGalleryStore() {
        return false;
    }

    private GallerySnapshot latest;

    @Override
    protected GallerySnapshot initialGallery() {
        return latest;
    }

    @Override
    protected void onGalleryUpdate(GallerySnapshot current) {
        latest = current;
        super.onGalleryUpdate(current);
    }

    private void invalidateGallery() {
        if (destroyed) return;
        dirty = true;
        // Finish the current pass. A burst of notifications needs at most one follow-up.
        if (!inFlight) scheduleRefresh();
    }

    private void scheduleRefresh() {
        // Do not postpone an already scheduled refresh during continuous downloads.
        if (refreshScheduled || !parentAlert.isShowing() || parentAlert.isDismissed()) return;
        refreshScheduled = true;
        AndroidUtilities.runOnUIThread(refresh, 250);
    }

    @Override
    public void loadGalleryPhotos() {
        if (destroyed) return;
        AndroidUtilities.cancelRunOnUIThread(refresh);
        refreshScheduled = false;
        int granted = MediaPickerGalleryLoader.getAccessSignature(applicationContext);
        if (permissions != granted) {
            permissions = granted;
            cancelQuery();
            dirty = true;
        }
        if (inFlight || dirty) onGalleryLoading();
        if (inFlight || !dirty) return;
        CancellationSignal cancellation = query = new CancellationSignal();
        inFlight = true;
        dirty = false;
        Thread worker = new Thread(() -> MediaPickerGalleryLoader.load(applicationContext, cancellation, (result, complete) -> {
            AndroidUtilities.runOnUIThread(() -> {
                if (destroyed || query != cancellation || cancellation.isCanceled()) return;
                if (complete) {
                    inFlight = false;
                    // Keep failed queries retryable on the next opening.
                    dirty |= result == null;
                }
                if (result != null) {
                    onGalleryUpdate(result);
                } else if (complete) {
                    loading = false;
                    progressView.showTextView();
                }
                if (complete && result != null && dirty) scheduleRefresh();
            });
        }), "media-picker-v2");
        worker.start();
    }

    private void cancelQuery() {
        if (query != null) {
            query.cancel();
            query = null;
        }
        inFlight = false;
    }

    @Override
    protected boolean isNoGalleryPermissions() {
        Context context = getContext();
        return !MediaPickerGalleryLoader.canRead(context, false)
                && (!shouldLoadAllMedia() || !MediaPickerGalleryLoader.canRead(context, true));
    }

    @Override
    public void onInit(boolean hasVideo, boolean hasPhoto, boolean hasDocuments) {
        super.onInit(hasVideo, hasPhoto, hasDocuments);
        loadGalleryPhotos();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadGalleryPhotos();
    }

    @Override
    public void onPause() {
        super.onPause();
        // ContentObserver covers full access. Selected-media access can change while paused
        // without a collection notification, so only that mode needs an unconditional refresh.
        if (!observingGallery || (permissions & 4) != 0 && (permissions & 3) != 3) {
            dirty = true;
        }
    }

    @Override
    public boolean onDismiss() {
        boolean consumed = super.onDismiss();
        if (!consumed) stopLoading();
        return consumed;
    }

    @Override
    public void onDismissWithButtonClick(int item) {
        super.onDismissWithButtonClick(item);
        stopLoading();
    }

    private void stopLoading() {
        if (inFlight) dirty = true;
        cancelQuery();
        AndroidUtilities.cancelRunOnUIThread(refresh);
        refreshScheduled = false;
    }

    @Override
    public void onDestroy() {
        if (destroyed) return;
        destroyed = true;
        stopLoading();
        applicationContext.getContentResolver().unregisterContentObserver(galleryObserver);
        super.onDestroy();
    }
}
