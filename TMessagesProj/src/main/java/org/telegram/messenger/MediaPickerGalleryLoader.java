package org.telegram.messenger;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.OperationCanceledException;
import android.provider.MediaStore;
import android.text.TextUtils;

import org.telegram.utils.gallery.GalleryItem;
import org.telegram.utils.gallery.GallerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;

/** Independent V2 gallery. Never publishes partial albums to the global GalleryStore. */
public final class MediaPickerGalleryLoader {
    private static final int FIRST_SCREEN_SIZE = 24;
    private static final int PREVIEW_SIZE = 96;

    public interface Callback {
        // Called on the worker thread. A null snapshot means the query failed.
        void onLoaded(GallerySnapshot snapshot, boolean complete);
    }

    private MediaPickerGalleryLoader() {}

    public static boolean canRead(Context context, boolean video) {
        return (getAccessSignature(context) & ((video ? 2 : 1) | 4)) != 0;
    }

    public static int getAccessSignature(Context context) {
        if (Build.VERSION.SDK_INT < 23) return 3;
        if (Build.VERSION.SDK_INT < 33) {
            return context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED ? 3 : 0;
        }
        return (context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ? 1 : 0)
                | (context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ? 2 : 0)
                | (Build.VERSION.SDK_INT >= 34 && context.checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED ? 4 : 0);
    }

    private static GallerySnapshot.Names names() {
        return new GallerySnapshot.Names(
                LocaleController.getString(R.string.AllMedia),
                LocaleController.getString(R.string.AllPhotos),
                LocaleController.getString(R.string.AllVideos));
    }

    public static void load(Context context, CancellationSignal cancellation, Callback callback) {
        try (MediaCursor images = open(context, false, cancellation);
             MediaCursor videos = open(context, true, cancellation)) {
            ArrayList<GalleryItem> photos = new ArrayList<>();
            ArrayList<GalleryItem> videosList = new ArrayList<>();
            HashMap<Integer, String> bucketNames = new HashMap<>();
            String cameraFolder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).getAbsolutePath() + "/Camera/";
            int version = 0;
            GallerySnapshot previous = null;
            int published = 0;
            // Merge already sorted cursors; each table stays in GalleryItem.ORDER within its own array.
            while (images.item != null || videos.item != null) {
                cancellation.throwIfCanceled();
                boolean fromImages = videos.item == null || images.item != null && images.item.date >= videos.item.date;
                MediaCursor next = fromImages ? images : videos;
                GalleryItem item = next.item;
                if (!TextUtils.isEmpty(next.bucketName)) {
                    bucketNames.putIfAbsent(item.bucketId, next.bucketName);
                }
                if (fromImages) {
                    photos.add(item);
                } else {
                    videosList.add(item);
                }
                int total = photos.size() + videosList.size();
                if (total == FIRST_SCREEN_SIZE || total == PREVIEW_SIZE) {
                    GallerySnapshot snapshot = GallerySnapshot.build(++version,
                            photos.toArray(new GalleryItem[0]), videosList.toArray(new GalleryItem[0]),
                            bucketNames, cameraFolder, names(), previous);
                    previous = snapshot;
                    published = total;
                    callback.onLoaded(snapshot, false);
                }
                next.advance(cancellation);
            }
            cancellation.throwIfCanceled();
            if (published != photos.size() + videosList.size() || previous == null) {
                callback.onLoaded(GallerySnapshot.build(++version,
                        photos.toArray(new GalleryItem[0]), videosList.toArray(new GalleryItem[0]),
                        bucketNames, cameraFolder, names(), previous), true);
            } else {
                callback.onLoaded(previous, true);
            }
        } catch (OperationCanceledException ignored) {
            // The picker was destroyed or a newer query replaced this one.
        } catch (Exception e) {
            FileLog.e(e);
            if (!cancellation.isCanceled()) callback.onLoaded(null, true);
        }
    }

    private static MediaCursor open(Context context, boolean video, CancellationSignal cancellation) {
        if (!canRead(context, video)) return new MediaCursor(null, video, cancellation);
        String date = Build.VERSION.SDK_INT > 28 ? MediaStore.MediaColumns.DATE_MODIFIED : MediaStore.Images.Media.DATE_TAKEN;
        String[] projection = {
                MediaStore.MediaColumns._ID, MediaStore.Images.Media.BUCKET_ID,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME, MediaStore.MediaColumns.DATA, date,
                video ? MediaStore.Video.Media.DURATION : MediaStore.Images.Media.ORIENTATION,
                MediaStore.MediaColumns.WIDTH, MediaStore.MediaColumns.HEIGHT, MediaStore.MediaColumns.SIZE
        };
        Uri uri = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        Cursor cursor = context.getContentResolver().query(uri, projection, null, null,
                date + " DESC, " + MediaStore.MediaColumns._ID + " DESC", cancellation);
        try {
            return new MediaCursor(cursor, video, cancellation);
        } catch (RuntimeException e) {
            if (cursor != null) cursor.close();
            throw e;
        }
    }

    private static final class MediaCursor implements AutoCloseable {
        private final Cursor cursor;
        private final boolean video;
        private GalleryItem item;
        private String bucketName;

        private MediaCursor(Cursor cursor, boolean video, CancellationSignal cancellation) {
            this.cursor = cursor;
            this.video = video;
            advance(cancellation);
        }

        private void advance(CancellationSignal cancellation) {
            item = null;
            while (cursor != null && cursor.moveToNext()) {
                cancellation.throwIfCanceled();
                String path = cursor.getString(3);
                if (TextUtils.isEmpty(path)) continue;
                bucketName = cursor.getString(2);
                item = new GalleryItem(cursor.getInt(0), cursor.getInt(1), video, cursor.getLong(4), path,
                        video ? 0 : cursor.getInt(5), video ? (int) (cursor.getLong(5) / 1000) : 0,
                        cursor.getInt(6), cursor.getInt(7), cursor.getLong(8));
                return;
            }
        }

        @Override
        public void close() {
            if (cursor != null) cursor.close();
        }
    }
}
