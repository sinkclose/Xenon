/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.ActionBar;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.RoundRectShape;
import android.os.Build;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.appcompat.view.ContextThemeWrapper;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;

import org.telegram.messenger.browser.Browser;
import org.telegram.messenger.utils.ViewOutlineProviderImpl;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.AttachableDrawable;
import org.telegram.ui.Components.EffectsTextView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LineProgressView;
import org.telegram.ui.Components.RLottieDrawable;
import org.telegram.ui.Components.RLottieImageView;
import org.telegram.ui.Components.CircularProgressDrawable;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.spoilers.SpoilersTextView;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.Stars.BalanceCloud;
import org.telegram.ui.Stars.StarsIntroActivity;

import java.util.ArrayList;
import java.util.Map;

public class AlertDialog extends Dialog implements Drawable.Callback, NotificationCenter.NotificationCenterDelegate {

    public static final int ALERT_TYPE_MESSAGE = 0;
    public static final int ALERT_TYPE_LOADING = 2;
    public static final int ALERT_TYPE_SPINNER = 3;

    public static final int BUTTON_NEGATIVE_2 = -4;

    private int customWidth = -1;
    private boolean customMaxHeight;
    private View customView;
    private View bottomView;
    private View aboveMessageView;
    private int customViewHeight = LayoutHelper.WRAP_CONTENT;
    private SpoilersTextView titleTextView;
    private TextView secondTitleTextView;
    private TextView subtitleTextView;
    private TextView messageTextView;
    private FrameLayout progressViewContainer;
    private FrameLayout titleContainer;
    private TextView progressViewTextView;
    private ScrollView contentScrollView;
    private LinearLayout scrollContainer;
    private ViewTreeObserver.OnScrollChangedListener onScrollChangedListener;
    private BitmapDrawable[] shadow = new BitmapDrawable[2];
    private boolean[] shadowVisibility = new boolean[2];
    private AnimatorSet[] shadowAnimation = new AnimatorSet[2];
    private int customViewOffset = 12;
    private boolean withCancelDialog;

    public TextView getMessageTextView() {
        return messageTextView;
    }

    private int dialogButtonColorKey = Theme.key_dialogButton;

    private OnCancelListener onCancelListener;

    private AlertDialog cancelDialog;

    private int lastScreenWidth;

    private OnClickListener onClickListener;
    private OnDismissListener onDismissListener;
    private Utilities.Callback<Runnable> overridenDissmissListener;

    private CharSequence[] items;
    private int[] itemIcons;
    private CharSequence title;
    private CharSequence secondTitle;
    private CharSequence subtitle;
    private CharSequence message;
    private int topResId;
    private View topView;
    private boolean topAnimationIsNew;
    private int topAnimationId;
    private int topAnimationSize;
    private Map<String, Integer> topAnimationLayerColors;
    private int topHeight = 132;
    private Drawable topDrawable;
    private int topBackgroundColor;
    private int topBackgroundColorKey = -1;  // >= 0: topBackgroundColor follows theme switches
    private Theme.ResourcesProvider topBackgroundResourcesProvider;

    /** top image / animation background drawn in a theme key color (resolved with the given provider, like Theme.getColor(key, resourcesProvider)) */
    public void setTopBackgroundColorKey(int key, Theme.ResourcesProvider resourcesProvider) {
        topBackgroundColorKey = key;
        topBackgroundResourcesProvider = resourcesProvider;
        topBackgroundColor = Theme.getColor(key, resourcesProvider);
    }

    private static class TopBackgroundDrawable extends Drawable implements Theme.Colorable {
        private final View view;
        private final GradientDrawable d;
        private final int size;
        private final int key;
        private final Theme.ResourcesProvider resourcesProvider;

        TopBackgroundDrawable(View view, int color, int size, int key, Theme.ResourcesProvider resourcesProvider) {
            this.view = view;
            this.size = size;
            this.key = key;
            this.resourcesProvider = resourcesProvider;
            d = new GradientDrawable();
            d.setColor(color);
            d.setCornerRadius(dp(128));
        }

        @Override
        public void updateColors() {
            if (key >= 0) {
                d.setColor(Theme.getColor(key, resourcesProvider));
                invalidateSelf();
            }
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            d.setBounds((int) ((view.getWidth() - size) / 2f), (int) ((view.getHeight() - size) / 2f), (int) ((view.getWidth() + size) / 2f), (int) ((view.getHeight() + size) / 2f));
            d.draw(canvas);
        }

        @Override
        public void setAlpha(int alpha) {
            d.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            d.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return d.getOpacity();
        }
    }
    private int progressViewStyle;
    private int currentProgress;

    private boolean messageTextViewClickable = true;

    private boolean canCacnel = true;

    private boolean dismissDialogByButtons = true;
    private boolean drawBackground;
    private boolean notDrawBackgroundOnTopView;
    private RLottieImageView topImageView;
    private CharSequence positiveButtonText;
    private OnButtonClickListener positiveButtonListener;
    private CharSequence negativeButtonText;
    private OnButtonClickListener negativeButtonListener;
    private CharSequence negative2ButtonText;
    private OnButtonClickListener negative2ButtonListener;
    private CharSequence neutralButtonText;
    private OnButtonClickListener neutralButtonListener;
    protected ViewGroup buttonsLayout;
    private LineProgressView lineProgressView;
    private TextView lineProgressViewPercent;
    private OnButtonClickListener onBackButtonListener;
    private int[] containerViewLocation = new int[2];

    public interface OnButtonClickListener {
        void onClick(AlertDialog dialog, int which);
    }

    private boolean checkFocusable = true;

    private Drawable shadowDrawable;
    private Rect backgroundPaddings;

    private float blurOpacity;
    private Bitmap blurBitmap;
    private Matrix blurMatrix;
    private BitmapShader blurShader;
    private Paint blurPaint;
    private Paint dimBlurPaint;

    private boolean focusable;

    private boolean verticalButtons;
    private boolean twoRowsButtonsWhenNeeded;
    private boolean buttonsInTwoRows;

    private Runnable dismissRunnable = this::dismiss;
    private Runnable showRunnable = () -> {
        if (isShowing()) {
            return;
        }
        try {
            show();
        } catch (Exception ignore) {

        }
    };

    private ArrayList<AlertDialogCell> itemViews = new ArrayList<>();
    private float aspectRatio;
    private boolean dimEnabled = true;
    private float dimAlpha = 0.32f;
    private boolean dimCustom = false;
    private final Theme.ResourcesProvider resourcesProvider;
    private boolean topAnimationAutoRepeat = true;
    private boolean blurredBackground;
    private boolean blurredNativeBackground;
    private int backgroundColor;
    float blurAlpha = 0.8f;
    private boolean blurBehind;
    private int additioanalHorizontalPadding;

    public void setBlurParams(float blurAlpha, boolean blurBehind, boolean blurBackground) {
        this.blurAlpha = blurAlpha;
        this.blurBehind = blurBehind;
        this.blurredBackground = blurBackground;
    }

    protected boolean supportsNativeBlur() {
        return false; // Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && LaunchActivity.systemBlurEnabled;
    }

    public void redPositive() {
        TextView button = (TextView) getButton(DialogInterface.BUTTON_POSITIVE);
        if (button != null) {
            ThemeBind.textColor(button, Theme.key_text_RedBold, themedColors);
        }
    }

    public static class AlertDialogCell extends FrameLayout {

        private final Theme.ResourcesProvider resourcesProvider;
        private TextView textView;
        private ImageView imageView;

        public AlertDialogCell(Context context, Theme.ResourcesProvider resourcesProvider) {
            super(context);
            this.resourcesProvider = resourcesProvider;

            ThemeBind.selectorBackground(this, Theme.createSelectorDrawable(getThemedColor(Theme.key_dialogButtonSelector), 2), null, ThemeBind.of(Theme.key_dialogButtonSelector), resourcesProvider);
            setPadding(dp(23), 0, dp(23), 0);

            imageView = new ImageView(context);
            imageView.setScaleType(ImageView.ScaleType.CENTER);
            ThemeBind.colorFilter(imageView, Theme.key_dialogIcon, resourcesProvider, PorterDuff.Mode.MULTIPLY);
            addView(imageView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 40, Gravity.CENTER_VERTICAL | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT)));

            textView = new TextView(context);
            textView.setLines(1);
            textView.setSingleLine(true);
            textView.setGravity(Gravity.CENTER_HORIZONTAL);
            textView.setEllipsize(TextUtils.TruncateAt.END);
            ThemeBind.textColor(textView, Theme.key_dialogTextBlack, resourcesProvider);
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(48), MeasureSpec.EXACTLY));
        }

        public void setTextColor(int color) {
            textView.setTextColor(color);
        }

        public void setGravity(int gravity) {
            textView.setGravity(gravity);
        }

        public void setTextAndIcon(CharSequence text, int icon) {
            textView.setText(text);
            if (icon != 0) {
                imageView.setImageResource(icon);
                imageView.setVisibility(VISIBLE);
                textView.setPadding(LocaleController.isRTL ? 0 : dp(56), 0, LocaleController.isRTL ? dp(56) : 0, 0);
            } else {
                imageView.setVisibility(INVISIBLE);
                textView.setPadding(0, 0, 0, 0);
            }
        }

        protected int getThemedColor(int key) {
            return Theme.getColor(key, resourcesProvider);
        }
    }

    public AlertDialog(Context context, int progressStyle) {
        this(context, progressStyle, null);
    }
    
    public AlertDialog(Context context, int progressStyle, Theme.ResourcesProvider resourcesProvider) {
        super(context, R.style.TransparentDialog);
        this.resourcesProvider = resourcesProvider;

        progressViewStyle = progressStyle;
        backgroundColor = getThemedColor(backgroundColorKey = Theme.key_dialogBackground);
        final boolean isDark = AndroidUtilities.computePerceivedBrightness(backgroundColor) < 0.721f;
        blurredNativeBackground = supportsNativeBlur() && progressViewStyle == ALERT_TYPE_MESSAGE;
        blurredBackground = (blurredNativeBackground || !supportsNativeBlur() && SharedConfig.getDevicePerformanceClass() >= SharedConfig.PERFORMANCE_CLASS_HIGH && LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)) && isDark;

        backgroundPaddings = new Rect();
        if (progressStyle != ALERT_TYPE_SPINNER || blurredBackground) {
            shadowDrawable = context.getResources().getDrawable(R.drawable.popup_fixed_alert4).mutate();
            blurOpacity = progressStyle == ALERT_TYPE_SPINNER ? 0.55f : (isDark ? 0.80f : 0.985f);
            shadowDrawable.setColorFilter(new PorterDuffColorFilter(backgroundColor, PorterDuff.Mode.MULTIPLY));
            shadowDrawable.getPadding(backgroundPaddings);
        }
        withCancelDialog = progressViewStyle == ALERT_TYPE_SPINNER;
    }

    private long shownAt;

    private boolean shouldReplaceWithSheet() {
        return zxc.iconic.xenon.NekoConfig.replaceDialogsWithSheet && progressViewStyle == 0;
    }

    private boolean shouldReplaceWithMaterial() {
        return zxc.iconic.xenon.NekoConfig.material3Dialogs && progressViewStyle == 0;
    }

    private static class SheetPrimaryButton extends TextView implements org.telegram.ui.Components.SheetButtonGlass.CustomAction {
        private boolean filled;
        private int fillColor;
        private org.telegram.ui.Components.SheetButtonGlass glass;

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            glass = org.telegram.ui.Components.SheetButtonGlass.attach(this);
        }

        @Override protected void onDetachedFromWindow() {
            if (glass != null) glass.detach();
            glass = null;
            super.onDetachedFromWindow();
        }

        @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
            if (glass != null) glass.touch(event);
            return super.dispatchTouchEvent(event);
        }

        @Override public void draw(android.graphics.Canvas canvas) {
            if (glass == null || !canvas.isHardwareAccelerated()) {
                super.draw(canvas);
                return;
            }
            int save = glass.begin(canvas, filled ? fillColor : Theme.getColor(Theme.key_buttonNeutral));
            if (getCurrentTextColor() != glass.foreground()) super.setTextColor(glass.foreground());
            onDraw(canvas);
            if (save >= 0) canvas.restoreToCount(save);
        }

        SheetPrimaryButton(Context context) {
            super(context);
        }

        void setFillColor(int color) {
            fillColor = color;
            int opaqueColor = ColorUtils.setAlphaComponent(color, 255);
            int textColor = ColorUtils.calculateContrast(Color.WHITE, opaqueColor)
                    >= ColorUtils.calculateContrast(Color.BLACK, opaqueColor) ? Color.WHITE : Color.BLACK;
            super.setTextColor(textColor);
            setBackground(Theme.AdaptiveRipple.filledRect(color, dp(24)));
            filled = true;
        }

        @Override
        public void setTextColor(int color) {
            if (filled) {
                // Callers mark destructive dialog actions by recoloring getButton().
                setFillColor(color);
            } else {
                super.setTextColor(color);
            }
        }
    }

    // internal helper for AlertDialog.show() path (via create()+BaseFragment.showDialog)
    private boolean tryShowAsReplacement() {
        if (shouldReplaceWithSheet()) {
            showAsBottomSheetInternal(null, null);
            return true;
        }
        if (shouldReplaceWithMaterial()) {
            // Propagate the result: dialogs with 4 buttons (neutral + negative2)
            // are not supported by the material replacement and must fall back
            // to the regular AlertDialog instead of being silently dropped.
            return showAsMaterialDialogInternalWithRed(null, null, null);
        }
        return false;
    }

    private void showAsBottomSheetInternal(OnDismissListener externalDismiss1, OnDismissListener externalDismiss2) {
        showAsBottomSheetInternal(externalDismiss1, externalDismiss2, new boolean[3]);
    }

    private void showAsBottomSheetInternal(OnDismissListener externalDismiss1, OnDismissListener externalDismiss2, boolean[] red) {
        Context context = getContext();
        Theme.ResourcesProvider rp = resourcesProvider;
        OnDismissListener dialogDismissListener = onDismissListener;
        // externalDismiss1 is sheetDismissListener from Builder, externalDismiss2 is onDismissListener override
        BottomSheet sheet = new BottomSheet(context, true, false, rp) {
            @Override
            public void dismissInternal() {
                super.dismissInternal();
                if (dialogDismissListener != null) {
                    dialogDismissListener.onDismiss(AlertDialog.this);
                }
                if (externalDismiss1 != null) {
                    externalDismiss1.onDismiss(AlertDialog.this);
                }
                if (externalDismiss2 != null) {
                    externalDismiss2.onDismiss(AlertDialog.this);
                }
            }
        };

        LinearLayout contentView = new LinearLayout(context);
        contentView.setOrientation(LinearLayout.VERTICAL);
        contentView.setPadding(dp(20), dp(24), dp(20), dp(8));

        if (topView != null) {
            AndroidUtilities.removeFromParent(topView);
            contentView.addView(topView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, dp(12)));
        }

        if (title != null) {
            TextView titleView = new TextView(context);
            titleView.setText(title);
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
            titleView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, rp));
            titleView.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
            titleView.setGravity(Gravity.CENTER);
            titleView.setPadding(0, 0, 0, dp(12));
            contentView.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }

        if (subtitle != null) {
            TextView subtitleView = new TextView(context);
            subtitleView.setText(subtitle);
            subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            subtitleView.setTextColor(Theme.getColor(Theme.key_dialogTextGray3, rp));
            subtitleView.setPadding(0, 0, 0, dp(12));
            contentView.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }

        if (aboveMessageView != null) {
            AndroidUtilities.removeFromParent(aboveMessageView);
            contentView.addView(aboveMessageView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, dp(12)));
        }

        if (message != null) {
            TextView messageView = new TextView(context);
            messageView.setText(message);
            messageView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            messageView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, rp));
            messageView.setPadding(0, 0, 0, dp(16));
            contentView.addView(messageView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }

        if (customView != null) {
            AndroidUtilities.removeFromParent(customView);
            contentView.addView(customView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, dp(12)));
        }

        if (items != null) {
            for (int a = 0; a < items.length; a++) {
                if (items[a] == null) continue;
                AlertDialogCell cell = new AlertDialogCell(context, rp);
                cell.setTextAndIcon(items[a], itemIcons != null ? itemIcons[a] : 0);
                cell.setTag(a);
                contentView.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));
                cell.setOnClickListener(v -> {
                    sheet.dismiss();
                    if (onClickListener != null) {
                        onClickListener.onClick(AlertDialog.this, (Integer) v.getTag());
                    }
                });
            }
        }

        if (bottomView != null) {
            AndroidUtilities.removeFromParent(bottomView);
            contentView.addView(bottomView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, dp(12)));
        }

        boolean hasPos = positiveButtonText != null;
        boolean hasNeg = negativeButtonText != null;
        boolean hasNeg2 = negative2ButtonText != null;
        boolean hasNeu = neutralButtonText != null;
        if (hasPos || hasNeg || hasNeg2 || hasNeu) {
            LinearLayout buttonsLayout = new LinearLayout(context);
            // Keep AlertDialog.getButtonsLayout()/getButton() working in sheet mode,
            // otherwise callers like BoostDialogs.applyDialogStyle() NPE (buttonsLayout == null).
            AlertDialog.this.buttonsLayout = buttonsLayout;
            buttonsLayout.setOrientation(LinearLayout.VERTICAL);
            buttonsLayout.setGravity(Gravity.CENTER_HORIZONTAL);
            buttonsLayout.setPadding(0, dp(12), 0, 0);
            if (zxc.iconic.xenon.NekoConfig.glassSheetButtons) {
                // Both the row and its padded parent must allow the pressed pill to expand.
                contentView.setClipToPadding(false);
                contentView.setClipChildren(false);
                buttonsLayout.setClipToPadding(false);
                buttonsLayout.setClipChildren(false);
                buttonsLayout.setPadding(0, dp(12), 0, dp(6));
            }
            int btnColor = Theme.getColor(Theme.key_dialogButton, rp);
            int redColor = getThemedColor(Theme.key_text_RedBold);

            if (hasNeg) {
                TextView negBtn = new SheetPrimaryButton(context);
                negBtn.setTag(Dialog.BUTTON_NEGATIVE);
                negBtn.setText(negativeButtonText);
                negBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
                boolean isRed = red != null && red.length > 1 && red[1];
                negBtn.setTextColor(isRed ? redColor : btnColor);
                negBtn.setGravity(Gravity.CENTER);
                negBtn.setPadding(dp(16), dp(10), dp(16), dp(10));
                if (!hasPos && !hasNeg2 && !hasNeu) {
                    int primaryColor = isRed ? redColor : Theme.getColor(Theme.key_featuredStickers_addButton, rp);
                    negBtn.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
                    ((SheetPrimaryButton) negBtn).setFillColor(primaryColor);
                } else {
                    negBtn.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, rp), 2));
                }
                negBtn.setOnClickListener(v -> {
                    sheet.dismiss();
                    if (negativeButtonListener != null) {
                        negativeButtonListener.onClick(AlertDialog.this, AlertDialog.BUTTON_NEGATIVE);
                    }
                });
                buttonsLayout.addView(negBtn, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 4, 0, 0));
            }
            if (hasNeg2) {
                TextView neg2Btn = new SheetPrimaryButton(context);
                neg2Btn.setTag(AlertDialog.BUTTON_NEGATIVE_2);
                neg2Btn.setText(negative2ButtonText);
                neg2Btn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
                neg2Btn.setTextColor(btnColor);
                neg2Btn.setGravity(Gravity.CENTER);
                neg2Btn.setPadding(dp(16), dp(10), dp(16), dp(10));
                neg2Btn.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, rp), 2));
                neg2Btn.setOnClickListener(v -> {
                    sheet.dismiss();
                    if (negative2ButtonListener != null) {
                        negative2ButtonListener.onClick(AlertDialog.this, AlertDialog.BUTTON_NEGATIVE_2);
                    }
                });
                buttonsLayout.addView(neg2Btn, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 4, 0, 0));
            }
            if (hasNeu) {
                TextView neuBtn = new SheetPrimaryButton(context);
                neuBtn.setTag(Dialog.BUTTON_NEUTRAL);
                neuBtn.setText(neutralButtonText);
                neuBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
                boolean isRed = red != null && red.length > 2 && red[2];
                neuBtn.setTextColor(isRed ? redColor : btnColor);
                neuBtn.setGravity(Gravity.CENTER);
                neuBtn.setPadding(dp(16), dp(10), dp(16), dp(10));
                neuBtn.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, rp), 2));
                neuBtn.setOnClickListener(v -> {
                    sheet.dismiss();
                    if (neutralButtonListener != null) {
                        neutralButtonListener.onClick(AlertDialog.this, AlertDialog.BUTTON_NEUTRAL);
                    }
                });
                buttonsLayout.addView(neuBtn, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 4, 0, 0));
            }
            if (hasPos) {
                SheetPrimaryButton posBtn = new SheetPrimaryButton(context);
                posBtn.setTag(Dialog.BUTTON_POSITIVE);
                posBtn.setText(positiveButtonText);
                posBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
                boolean isRed = red != null && red.length > 0 && red[0];
                int primaryColor = isRed ? redColor : Theme.getColor(Theme.key_featuredStickers_addButton, rp);
                posBtn.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
                posBtn.setGravity(Gravity.CENTER);
                posBtn.setPadding(dp(16), dp(10), dp(16), dp(10));
                posBtn.setFillColor(primaryColor);
                posBtn.setOnClickListener(v -> {
                    sheet.dismiss();
                    if (positiveButtonListener != null) {
                        positiveButtonListener.onClick(AlertDialog.this, AlertDialog.BUTTON_POSITIVE);
                    }
                });
                buttonsLayout.addView(posBtn, 0, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 4, 0, 4));
            }
            contentView.addView(buttonsLayout, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }

        ScrollView scrollView = new ScrollView(context);
        scrollView.addView(contentView);

        sheet.setCustomView(scrollView);
        sheet.show();
        zxc.iconic.xenon.helpers.RoundedUiFonts.observe(contentView);
    }

    private void showAsMaterialDialogInternal(OnDismissListener externalDismiss1, OnDismissListener externalDismiss2) {
        showAsMaterialDialogInternalWithRed(null, externalDismiss1, externalDismiss2);
    }

    private void setMaterialDialogItems(MaterialAlertDialogBuilder builder) {
        if (items == null) return;
        ArrayList<CharSequence> visibleItems = new ArrayList<>(items.length);
        ArrayList<Integer> itemIndices = new ArrayList<>(items.length);
        for (int i = 0; i < items.length; i++) {
            if (items[i] == null) continue;
            visibleItems.add(items[i]);
            itemIndices.add(i);
        }
        if (visibleItems.isEmpty()) return;
        // Legacy dialogs hide null rows but keep their original indices for click callbacks.
        builder.setItems(visibleItems.toArray(new CharSequence[0]), (d, which) -> {
            if (onClickListener != null) onClickListener.onClick(AlertDialog.this, itemIndices.get(which));
        });
    }

    private boolean showAsMaterialDialogInternalWithRed(boolean[] red, OnDismissListener externalDismiss1, OnDismissListener externalDismiss2) {
        // fallback for 4 buttons
        if (neutralButtonText != null && negative2ButtonText != null) {
            return false;
        }
        Context context = getContext();
        Theme.ResourcesProvider rp = resourcesProvider;

        OnDismissListener dialogDismissListener = onDismissListener;

        Context themedContext = new ContextThemeWrapper(context, com.google.android.material.R.style.Theme_Material3_DayNight);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(
                themedContext,
                com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog);

        if (title != null) builder.setTitle(title);
        if (subtitle != null) {
            CharSequence fullMsg = message != null ? TextUtils.concat(subtitle, "\n\n", message) : subtitle;
            builder.setMessage(fullMsg);
        } else if (message != null) builder.setMessage(message);
        if (customView != null) {
            AndroidUtilities.removeFromParent(customView);
            // Legacy custom content supplies its own horizontal insets, but
            // Material does not add the legacy dialog's top/bottom spacing.
            FrameLayout customContainer = new FrameLayout(context);
            customContainer.setPadding(0, title == null && message == null && subtitle == null ? dp(24) : 0, 0, dp(8));
            customContainer.addView(customView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, customViewHeight));
            builder.setView(customContainer);
        }
        setMaterialDialogItems(builder);
        if (positiveButtonText != null) {
            builder.setPositiveButton(positiveButtonText, (d, w) -> {
                if (positiveButtonListener != null)
                    positiveButtonListener.onClick(AlertDialog.this, AlertDialog.BUTTON_POSITIVE);
            });
        }
        if (negativeButtonText != null) {
            builder.setNegativeButton(negativeButtonText, (d, w) -> {
                if (negativeButtonListener != null)
                    negativeButtonListener.onClick(AlertDialog.this, AlertDialog.BUTTON_NEGATIVE);
            });
        }
        if (neutralButtonText != null) {
            builder.setNeutralButton(neutralButtonText, (d, w) -> {
                if (neutralButtonListener != null)
                    neutralButtonListener.onClick(AlertDialog.this, AlertDialog.BUTTON_NEUTRAL);
            });
        } else if (negative2ButtonText != null) {
            builder.setNeutralButton(negative2ButtonText, (d, w) -> {
                if (negative2ButtonListener != null)
                    negative2ButtonListener.onClick(AlertDialog.this, AlertDialog.BUTTON_NEGATIVE_2);
            });
        }

        builder.setOnDismissListener(d -> {
            if (dialogDismissListener != null)
                dialogDismissListener.onDismiss(AlertDialog.this);
            if (externalDismiss1 != null)
                externalDismiss1.onDismiss(AlertDialog.this);
            if (externalDismiss2 != null)
                externalDismiss2.onDismiss(AlertDialog.this);
        });

        androidx.appcompat.app.AlertDialog dialog = builder.show();

        int bgColor = Theme.getColor(Theme.key_dialogBackground, rp);
        int textColor = Theme.getColor(Theme.key_dialogTextBlack, rp);
        int buttonColor = Theme.getColor(Theme.key_dialogButton, rp);

        if (dialog.getWindow() != null) {
            int maxWidth;
            if (AndroidUtilities.isTablet()) {
                if (AndroidUtilities.isSmallTablet()) {
                    maxWidth = dp(446);
                } else {
                    maxWidth = dp(496);
                }
            } else {
                maxWidth = dp(356);
            }
            int calculatedWidth = AndroidUtilities.displaySize.x - dp(56);
            dialog.getWindow().setLayout(Math.min(maxWidth, calculatedWidth), WindowManager.LayoutParams.WRAP_CONTENT);

            com.google.android.material.shape.MaterialShapeDrawable bg = new com.google.android.material.shape.MaterialShapeDrawable();
            bg.setShapeAppearanceModel(com.google.android.material.shape.ShapeAppearanceModel.builder()
                    .setAllCornerSizes(new com.google.android.material.shape.AbsoluteCornerSize(AndroidUtilities.dp(28)))
                    .build());
            bg.setFillColor(android.content.res.ColorStateList.valueOf(bgColor));
            dialog.getWindow().setBackgroundDrawable(bg);
        }

        int titleId = context.getResources().getIdentifier("alertTitle", "id", "android");
        TextView titleView = titleId != 0 ? dialog.findViewById(titleId) : null;
        if (titleView != null) titleView.setTextColor(textColor);
        int messageId = context.getResources().getIdentifier("message", "id", "android");
        TextView messageView = messageId != 0 ? dialog.findViewById(messageId) : null;
        if (messageView != null) messageView.setTextColor(textColor);

        if (red != null) {
            int[] btnIds = {DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_NEUTRAL};
            for (int btnId : btnIds) {
                TextView button = (TextView) dialog.getButton(btnId);
                if (button == null) continue;
                int idx = (-btnId) - 1;
                if (idx >= 0 && idx < red.length && red[idx]) {
                    button.setTextColor(getThemedColor(Theme.key_text_RedBold));
                } else {
                    button.setTextColor(buttonColor);
                }
            }
        } else {
            int[] btnIds = {DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_NEUTRAL};
            for (int btnId : btnIds) {
                TextView button = (TextView) dialog.getButton(btnId);
                if (button != null) button.setTextColor(buttonColor);
            }
        }
        // Expose the visible Material buttons to legacy callers so that color,
        // text and enabled-state updates affect the dialog itself.
        buttonsLayout = null;
        int[] materialButtonIds = {DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_NEUTRAL};
        for (int buttonId : materialButtonIds) {
            TextView button = dialog.getButton(buttonId);
            if (button == null) continue;
            button.setTag(buttonId == DialogInterface.BUTTON_NEUTRAL && neutralButtonText == null && negative2ButtonText != null
                    ? AlertDialog.BUTTON_NEGATIVE_2 : buttonId);
            if (button.getParent() instanceof ViewGroup) {
                buttonsLayout = (ViewGroup) button.getParent();
            }
        }
        return true;
    }

    @Override
    public void show() {
        if (!AndroidUtilities.isSafeToShow(getContext())) return;
        if (tryShowAsReplacement()) {
            return;
        }
        dismissed = false;
        super.show();
        zxc.iconic.xenon.helpers.ClientFonts.observeWindow(getWindow().getDecorView());
        zxc.iconic.xenon.helpers.RoundedUiFonts.observe(getWindow().getDecorView());
        if (progressViewContainer != null && progressViewStyle == ALERT_TYPE_SPINNER) {
            progressViewContainer.setScaleX(0);
            progressViewContainer.setScaleY(0);
            progressViewContainer.animate()
                .scaleX(1f).scaleY(1f)
                .setInterpolator(new OvershootInterpolator(1.3f))
                .setDuration(190)
                .start();
        }
        shownAt = System.currentTimeMillis();
    }

    public void setCancelDialog(boolean enable) {
        withCancelDialog = enable;
    }

    public class AlertDialogView extends LinearLayout implements Theme.Colorable {
        public AlertDialogView(Context context) {
            super(context);
        }

        @Override
        public void updateColors() {
            updateThemeColors();
        }

        private boolean inLayout;

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (withCancelDialog) {
                showCancelAlert();
                return false;
            }
            return super.onTouchEvent(event) || true;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            if (withCancelDialog) {
                showCancelAlert();
                return false;
            }
            return super.onInterceptTouchEvent(ev);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            if (progressViewStyle == ALERT_TYPE_SPINNER) {
                final int spinnerCardMeasure = zxc.iconic.xenon.NekoConfig.wavyEnabled ? dp(56) : dp(86);
                progressViewContainer.measure(MeasureSpec.makeMeasureSpec(spinnerCardMeasure, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(spinnerCardMeasure, MeasureSpec.EXACTLY));
                setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec));
            } else {
                inLayout = true;
                int width = MeasureSpec.getSize(widthMeasureSpec);
                int height = MeasureSpec.getSize(heightMeasureSpec);

                if (customWidth > 0) {
                    width = customWidth + backgroundPaddings.left + backgroundPaddings.right;
                }

                int maxContentHeight;
                int availableHeight = maxContentHeight = height - getPaddingTop() - getPaddingBottom();
                int availableWidth = width - getPaddingLeft() - getPaddingRight();

                int childWidthMeasureSpec = MeasureSpec.makeMeasureSpec(availableWidth - dp(48), MeasureSpec.EXACTLY);
                int childFullWidthMeasureSpec = MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.EXACTLY);
                LayoutParams layoutParams;

                if (buttonsLayout != null) {
                    int count = buttonsLayout.getChildCount();
                    for (int a = 0; a < count; a++) {
                        View child = buttonsLayout.getChildAt(a);
                        if (child instanceof TextView) {
                            TextView button = (TextView) child;
                            button.setMaxWidth(dp((availableWidth - dp(24)) / 2));
                        }
                    }
                    buttonsLayout.measure(childFullWidthMeasureSpec, heightMeasureSpec);
                    layoutParams = (LayoutParams) buttonsLayout.getLayoutParams();
                    availableHeight -= buttonsLayout.getMeasuredHeight() + layoutParams.bottomMargin + layoutParams.topMargin;
                }
                if (secondTitleTextView != null) {
                    secondTitleTextView.measure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(childWidthMeasureSpec), MeasureSpec.AT_MOST), heightMeasureSpec);
                }
                if (titleTextView != null) {
                    if (secondTitleTextView != null) {
                        titleTextView.measure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(childWidthMeasureSpec) - secondTitleTextView.getMeasuredWidth() - dp(8), MeasureSpec.EXACTLY), heightMeasureSpec);
                    } else {
                        titleTextView.measure(childWidthMeasureSpec, heightMeasureSpec);
                    }
                }
                if (titleContainer != null) {
                    titleContainer.measure(childWidthMeasureSpec, heightMeasureSpec);
                    layoutParams = (LayoutParams) titleContainer.getLayoutParams();
                    availableHeight -= titleContainer.getMeasuredHeight() + layoutParams.bottomMargin + layoutParams.topMargin;
                }
                if (subtitleTextView != null) {
                    subtitleTextView.measure(childWidthMeasureSpec, heightMeasureSpec);
                    layoutParams = (LayoutParams) subtitleTextView.getLayoutParams();
                    availableHeight -= subtitleTextView.getMeasuredHeight() + layoutParams.bottomMargin + layoutParams.topMargin;
                }
                if (topImageView != null) {
                    topImageView.measure(MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(topHeight), MeasureSpec.EXACTLY));
                    availableHeight -= topImageView.getMeasuredHeight();
                }
                if (topView != null) {
                    int w = width;
                    int h;
                    if (aspectRatio >= 0) {
                        if (aspectRatio == 0) {
                            float scale = w / 936.0f;
                            h = (int) (354 * scale);
                        } else {
                            h = (int) (w * aspectRatio);
                        }
                        topView.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
                        topView.getLayoutParams().height = h;
                    } else {
                        topView.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), heightMeasureSpec);
                    }
                    availableHeight -= topView.getMeasuredHeight();
                }
                if (progressViewStyle == ALERT_TYPE_MESSAGE) {
                    layoutParams = (LayoutParams) contentScrollView.getLayoutParams();

                    if (customView != null&& buttonsLayout != null) {
                        layoutParams.topMargin = titleTextView == null && messageTextView.getVisibility() == GONE && items == null ? dp(16) : 0;
                        layoutParams.bottomMargin = buttonsLayout == null ? dp(8) : 0;
                    } else if (items != null || customView != null) {
                        layoutParams.topMargin = titleTextView == null && messageTextView.getVisibility() == GONE ? dp(8) : 0;
                        layoutParams.bottomMargin = dp(8);
                    } else if (messageTextView.getVisibility() == VISIBLE) {
                        layoutParams.topMargin = titleTextView == null ? dp(19) : 0;
                        layoutParams.bottomMargin = dp(20);
                    }

                    availableHeight -= layoutParams.bottomMargin + layoutParams.topMargin;
                    contentScrollView.measure(childFullWidthMeasureSpec, MeasureSpec.makeMeasureSpec(availableHeight, MeasureSpec.AT_MOST));
                    availableHeight -= contentScrollView.getMeasuredHeight();
                } else {
                    if (progressViewContainer != null) {
                        progressViewContainer.measure(childWidthMeasureSpec, MeasureSpec.makeMeasureSpec(availableHeight, MeasureSpec.AT_MOST));
                        layoutParams = (LayoutParams) progressViewContainer.getLayoutParams();
                        availableHeight -= progressViewContainer.getMeasuredHeight() + layoutParams.bottomMargin + layoutParams.topMargin;
                    } else if (messageTextView != null) {
                        messageTextView.measure(childWidthMeasureSpec, MeasureSpec.makeMeasureSpec(availableHeight, MeasureSpec.AT_MOST));
                        if (messageTextView.getVisibility() != GONE) {
                            layoutParams = (LayoutParams) messageTextView.getLayoutParams();
                            availableHeight -= messageTextView.getMeasuredHeight() + layoutParams.bottomMargin + layoutParams.topMargin;
                        }
                    }
                    if (lineProgressView != null) {
                        lineProgressView.measure(childWidthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(4), MeasureSpec.EXACTLY));
                        layoutParams = (LayoutParams) lineProgressView.getLayoutParams();
                        availableHeight -= lineProgressView.getMeasuredHeight() + layoutParams.bottomMargin + layoutParams.topMargin;

                        lineProgressViewPercent.measure(childWidthMeasureSpec, MeasureSpec.makeMeasureSpec(availableHeight, MeasureSpec.AT_MOST));
                        layoutParams = (LayoutParams) lineProgressViewPercent.getLayoutParams();
                        availableHeight -= lineProgressViewPercent.getMeasuredHeight() + layoutParams.bottomMargin + layoutParams.topMargin;
                    }
                }

                setMeasuredDimension(width, maxContentHeight - availableHeight + getPaddingTop() + getPaddingBottom() - (topAnimationIsNew ? dp(8) : 0));
                inLayout = false;

                if (lastScreenWidth != AndroidUtilities.displaySize.x) {
                    AndroidUtilities.runOnUIThread(() -> {
                        lastScreenWidth = AndroidUtilities.displaySize.x;
                        final int calculatedWidth = AndroidUtilities.displaySize.x - dp(56);
                        int maxWidth;
                        if (AndroidUtilities.isTablet()) {
                            if (AndroidUtilities.isSmallTablet()) {
                                maxWidth = dp(446);
                            } else {
                                maxWidth = dp(496);
                            }
                        } else {
                            maxWidth = dp(356);
                        }

                        final int dialogWidth = Math.min(maxWidth, calculatedWidth) + backgroundPaddings.left + backgroundPaddings.right;
                        if (needStarsBalance) {
                            // the window is fullscreen here: resize the dialog inside it instead of the window
                            final ViewGroup.LayoutParams lp = getLayoutParams();
                            if (lp != null && lp.width != dialogWidth) {
                                lp.width = dialogWidth;
                                requestLayout();
                            }
                            return;
                        }
                        Window window = getWindow();
                        WindowManager.LayoutParams params = new WindowManager.LayoutParams();
                        params.copyFrom(window.getAttributes());
                        params.width = dialogWidth;
                        try {
                            window.setAttributes(params);
                        } catch (Throwable e) {
                            FileLog.e(e);
                        }
                    });
                }
            }
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (progressViewStyle == ALERT_TYPE_SPINNER) {
                int x = (r - l - progressViewContainer.getMeasuredWidth()) / 2;
                int y = (b - t - progressViewContainer.getMeasuredHeight()) / 2;
                progressViewContainer.layout(x, y, x + progressViewContainer.getMeasuredWidth(), y + progressViewContainer.getMeasuredHeight());
            } else if (contentScrollView != null) {
                if (onScrollChangedListener == null) {
                    onScrollChangedListener = () -> {
                        runShadowAnimation(0, titleTextView != null && contentScrollView.getScrollY() > scrollContainer.getTop());
                        runShadowAnimation(1, buttonsLayout != null && contentScrollView.getScrollY() + contentScrollView.getHeight() < scrollContainer.getBottom());
                        contentScrollView.invalidate();
                    };
                    contentScrollView.getViewTreeObserver().addOnScrollChangedListener(onScrollChangedListener);
                }
                onScrollChangedListener.onScrollChanged();
            }

            getLocationOnScreen(containerViewLocation);
            if (blurMatrix != null && blurShader != null) {
                blurMatrix.reset();
                blurMatrix.postScale(8f, 8f);
                blurMatrix.postTranslate(-containerViewLocation[0], -containerViewLocation[1]);
                blurShader.setLocalMatrix(blurMatrix);
            }
        }

        @Override
        public void requestLayout() {
            if (inLayout) {
                return;
            }
            super.requestLayout();
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        private AnimatedFloat blurPaintAlpha = new AnimatedFloat(0, this);
        private Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        public void draw(Canvas canvas) {
            if (blurredBackground && !blurredNativeBackground) {
                float r;
                if (progressViewStyle == ALERT_TYPE_SPINNER && progressViewContainer != null) {
                    r = zxc.iconic.xenon.NekoConfig.wavyEnabled
                            ? progressViewContainer.getWidth() * progressViewContainer.getScaleX() / 2f
                            : dp(18);
                    float w = progressViewContainer.getWidth() * progressViewContainer.getScaleX();
                    float h = progressViewContainer.getHeight() * progressViewContainer.getScaleY();
                    AndroidUtilities.rectTmp.set(
                            (getWidth() - w) / 2f,
                            (getHeight() - h) / 2f,
                            (getWidth() + w) / 2f,
                            (getHeight() + h) / 2f
                    );
                } else {
                    r = dp(20);
                    AndroidUtilities.rectTmp.set(getPaddingLeft(), getPaddingTop(), getMeasuredWidth() - getPaddingRight(), getMeasuredHeight() - getPaddingBottom());
                }

                // draw blur of background
                float blurAlpha = blurPaintAlpha.set(blurPaint != null ? 1f : 0f);
                if (blurPaint != null) {
                    blurPaint.setAlpha((int) (0xFF * blurAlpha));
                    canvas.drawRoundRect(AndroidUtilities.rectTmp, r, r, blurPaint);
                }

                // draw dim above blur
                if (dimBlurPaint == null) {
                    dimBlurPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    dimBlurPaint.setColor(ColorUtils.setAlphaComponent(0xff000000, (int) (0xFF * dimAlpha)));
                }
                canvas.drawRoundRect(AndroidUtilities.rectTmp, r, r, dimBlurPaint);

                // draw background
                backgroundPaint.setColor(backgroundColor);
                backgroundPaint.setAlpha((int) (backgroundPaint.getAlpha() * (blurAlpha * (blurOpacity - 1f) + 1f)));
                canvas.drawRoundRect(AndroidUtilities.rectTmp, r, r, backgroundPaint);
            }
            super.draw(canvas);
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (drawBackground && !blurredBackground) {
                shadowDrawable.setBounds(0, 0, getMeasuredWidth(), getMeasuredHeight());
                if (topView != null && notDrawBackgroundOnTopView) {
                    int clipTop = topView.getBottom();
                    canvas.save();
                    canvas.clipRect(0, clipTop, getMeasuredWidth(), getMeasuredHeight());
                    shadowDrawable.draw(canvas);
                    canvas.restore();
                } else {
                    shadowDrawable.draw(canvas);
                }
            }
            super.dispatchDraw(canvas);
        }
    }

    private boolean needStarsBalance;

    private int getDialogWidth() {
        final int calculatedWidth = AndroidUtilities.displaySize.x - dp(48) - additioanalHorizontalPadding * 2;
        int maxWidth;
        if (AndroidUtilities.isTablet()) {
            if (AndroidUtilities.isSmallTablet()) {
                maxWidth = dp(446);
            } else {
                maxWidth = dp(496);
            }
        } else {
            maxWidth = dp(356);
        }
        return Math.min(maxWidth, calculatedWidth) + backgroundPaddings.left + backgroundPaddings.right;
    }
    public AlertDialog setShowStarsBalance(boolean show) {
        needStarsBalance = show;
        return this;
    }

    public FrameLayout getFullscreenContainerView() {
        return fullscreenContainerView;
    }

    private FrameLayout fullscreenContainerView;

    public BalanceCloud getStarsBalanceCloud() {
        return starsBalanceCloud;
    }

    private BalanceCloud starsBalanceCloud;

    private AlertDialogView containerView;

    private int backgroundColorKey = -1;

    // re-applies theme colors that are not ThemeBind bindings (called on theme color updates through AlertDialogView)
    // Lottie layers colored with the top background color follow its key (setTopBackgroundColorKey)
    private int topLayerThemedColor;

    private void updateTopAnimationLayerColors() {
        if (topBackgroundColorKey < 0 || topAnimationLayerColors == null || topImageView == null || topImageView.getAnimatedDrawable() == null) {
            return;
        }
        final int color = Theme.getColor(topBackgroundColorKey, topBackgroundResourcesProvider);
        if (color == topLayerThemedColor) {
            return;
        }
        final RLottieDrawable drawable = topImageView.getAnimatedDrawable();
        for (Map.Entry<String, Integer> en : topAnimationLayerColors.entrySet()) {
            if (en.getValue() != null && en.getValue() == topLayerThemedColor) {
                en.setValue(color);
                drawable.setLayerColor(en.getKey(), color);
            }
        }
        topLayerThemedColor = color;
    }

    private int lastScrollGlowColor, lastTitleTextColor, lastMessageTextColor;

    private void updateThemeColors() {
        try {
            updateTopAnimationLayerColors();
            if (backgroundColorKey >= 0) {
                final int color = getThemedColor(backgroundColorKey);
                if (color != backgroundColor) {
                    backgroundColor = color;
                    if (shadowDrawable != null) {
                        shadowDrawable.setColorFilter(new PorterDuffColorFilter(backgroundColor, PorterDuff.Mode.MULTIPLY));
                    }
                    if (progressViewContainer != null && progressViewContainer.getBackground() instanceof ShapeDrawable) {
                        Theme.setDrawableColor(progressViewContainer.getBackground(), backgroundColor);
                    }
                    if (containerView != null) {
                        containerView.invalidate();
                    }
                }
            }
            if (lineProgressView != null) {
                lineProgressView.setProgressColor(getThemedColor(Theme.key_dialogLineProgress));
                lineProgressView.setBackColor(getThemedColor(Theme.key_dialogLineProgressBackground));
                lineProgressView.invalidate();
            }
            if (contentScrollView != null) {
                final int glow = getThemedColor(Theme.key_dialogScrollGlow);
                if (glow != lastScrollGlowColor) {
                    lastScrollGlowColor = glow;
                    AndroidUtilities.setScrollViewEdgeEffectColor(contentScrollView, glow);
                }
            }
            if (!customTextColor) {
                // only while the view still shows the color applied here (callers may recolor via getMessageTextView())
                if (titleTextView != null && titleTextView.getCurrentTextColor() == lastTitleTextColor) {
                    titleTextView.setTextColor(lastTitleTextColor = getThemedColor(Theme.key_dialogTextBlack));
                }
                if (messageTextView != null && messageTextView.getCurrentTextColor() == lastMessageTextColor) {
                    messageTextView.setTextColor(lastMessageTextColor = getThemedColor(topAnimationIsNew ? Theme.key_windowBackgroundWhiteGrayText : Theme.key_dialogTextBlack));
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
    public AlertDialogView getContainerView() {
        return containerView;
    }

    protected View inflateContent(boolean setContent) {
        containerView = new AlertDialogView(getContext());
        containerView.setOrientation(LinearLayout.VERTICAL);
        if ((blurredBackground || progressViewStyle == ALERT_TYPE_SPINNER) && progressViewStyle != ALERT_TYPE_LOADING) {
            containerView.setBackground(null);
            containerView.setPadding(0, 0, 0, 0);
            if (blurredBackground && !blurredNativeBackground) {
                containerView.setWillNotDraw(false);
            }
            drawBackground = false;
        } else {
            if (notDrawBackgroundOnTopView) {
                Rect rect = new Rect();
                shadowDrawable.getPadding(rect);
                containerView.setPadding(rect.left, rect.top, rect.right, rect.bottom);
                drawBackground = true;
            } else {
                containerView.setBackground(null);
                containerView.setPadding(0, 0, 0, 0);
                containerView.setBackground(shadowDrawable);

                containerView.setOutlineProvider(ViewOutlineProviderImpl.boundsWithPaddingRoundRect(dp(8), dp(20)));
                containerView.setClipToOutline(true);

                drawBackground = false;
            }
        }
        View rootView = containerView;
        if (needStarsBalance) {
            if (fullscreenContainerView == null) {
                fullscreenContainerView = new FrameLayout(getContext());
                fullscreenContainerView.setOnClickListener(v -> {
                    dismiss();
                });
            }
            if (starsBalanceCloud == null) {
                starsBalanceCloud = new BalanceCloud(getContext(), UserConfig.selectedAccount, resourcesProvider);
                ScaleStateListAnimator.apply(starsBalanceCloud);
                starsBalanceCloud.setOnClickListener(v -> {
                    new StarsIntroActivity.StarsOptionsSheet(getContext(), resourcesProvider).show();
                });
            }
            AndroidUtilities.removeFromParent(containerView);
            AndroidUtilities.removeFromParent(starsBalanceCloud);
            fullscreenContainerView.addView(containerView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));
            fullscreenContainerView.addView(starsBalanceCloud, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 48, 0, 0));
            rootView = fullscreenContainerView;
        }
        if (setContent) {
            if (needStarsBalance) {
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
                lp.gravity = Gravity.FILL;
                setContentView(rootView, lp);
            } else if (customWidth > 0) {
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.gravity = Gravity.CENTER;
                setContentView(rootView, lp);
            } else {
                setContentView(rootView);
            }
        }

        final boolean hasButtons = positiveButtonText != null || negativeButtonText != null || negative2ButtonText != null || neutralButtonText != null;

        if (topResId != 0 || topAnimationId != 0 || topDrawable != null) {
            topImageView = new RLottieImageView(getContext());
            if (topDrawable != null) {
                topImageView.setImageDrawable(topDrawable);
                if (topDrawable instanceof AttachableDrawable) {
                    final AttachableDrawable d = (AttachableDrawable) topDrawable;
                    topImageView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                        @Override
                        public void onViewAttachedToWindow(@NonNull View v) {
                            d.onAttachedToWindow(null);
                        }
                        @Override
                        public void onViewDetachedFromWindow(@NonNull View v) {
                            d.onDetachedFromWindow(null);
                        }
                    });
                    d.setParent(topImageView);
                }
            } else if (topResId != 0) {
                topImageView.setImageResource(topResId);
            } else {
                topImageView.setAutoRepeat(topAnimationAutoRepeat);
                topImageView.setAnimation(topAnimationId, topAnimationSize, topAnimationSize);
                if (topAnimationLayerColors != null) {
                    RLottieDrawable drawable = topImageView.getAnimatedDrawable();
                    for (Map.Entry<String, Integer> en : topAnimationLayerColors.entrySet()) {
                        drawable.setLayerColor(en.getKey(), en.getValue());
                    }
                    topLayerThemedColor = topBackgroundColor;
                }
                topImageView.playAnimation();
            }
            topImageView.setScaleType(ImageView.ScaleType.CENTER);
            if (topAnimationIsNew) {
                topImageView.setBackground(new TopBackgroundDrawable(topImageView, topBackgroundColor, topAnimationSize + dp(52), topBackgroundColorKey, topBackgroundResourcesProvider));
                topHeight = 92;
            } else if (topBackgroundColorKey >= 0) {
                ThemeBind.fillBackground(topImageView, Theme.createRoundRectDrawable(dp(10), 0, topBackgroundColor), ThemeBind.of(topBackgroundColorKey), topBackgroundResourcesProvider);
            } else {
                topImageView.setBackground(Theme.createRoundRectDrawable(dp(10), 0, topBackgroundColor));
            }
            if (topAnimationIsNew) {
                topImageView.setTranslationY(dp(16));
            } else {
                topImageView.setTranslationY(0);
            }
            topImageView.setPadding(0, 0, 0, 0);
            containerView.addView(topImageView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, topHeight, Gravity.LEFT | Gravity.TOP, 0, 0, 0, 0));
        } else if (topView != null) {
            topView.setPadding(0, 0, 0, 0);
            containerView.addView(topView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, topHeight, Gravity.LEFT | Gravity.TOP, 0, 0, 0, 0));
        }

        if (title != null) {
            titleContainer = new FrameLayout(getContext());
            containerView.addView(titleContainer, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, topAnimationIsNew ? Gravity.CENTER_HORIZONTAL : 0, 24, 0, 24, 0));

            titleTextView = new SpoilersTextView(getContext(), false);
            NotificationCenter.listenEmojiLoading(titleTextView);
            titleTextView.cacheType = AnimatedEmojiDrawable.CACHE_TYPE_ALERT_PREVIEW;
            titleTextView.setText(title);
            titleTextView.setTextColor(lastTitleTextColor = getThemedColor(Theme.key_dialogTextBlack)); // re-applied in updateThemeColors unless customTextColor
            titleTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
            titleTextView.setTypeface(AndroidUtilities.bold());
            titleTextView.setGravity((topAnimationIsNew ? Gravity.CENTER_HORIZONTAL : LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP);
            titleContainer.addView(titleTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (topAnimationIsNew ? Gravity.CENTER_HORIZONTAL : LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, 0, 19, 0, topAnimationIsNew ? 4 : (subtitle != null ? 2 : (items != null ? 14 : 10))));
        }

        if (secondTitle != null && title != null) {
            secondTitleTextView = new TextView(getContext());
            secondTitleTextView.setText(secondTitle);
            ThemeBind.textColor(secondTitleTextView, Theme.key_dialogTextGray3, themedColors);
            secondTitleTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
            secondTitleTextView.setGravity((LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP);
            titleContainer.addView(secondTitleTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP, 0, 21, 0, 0));
        }

        if (subtitle != null) {
            subtitleTextView = new TextView(getContext());
            subtitleTextView.setText(subtitle);
            ThemeBind.textColor(subtitleTextView, Theme.key_dialogIcon, themedColors);
            subtitleTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            subtitleTextView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP);
            containerView.addView(subtitleTextView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, 24, 0, 24, items != null ? 14 : 10));
        }

        if (progressViewStyle == ALERT_TYPE_MESSAGE) {
            shadow[0] = (BitmapDrawable) getContext().getResources().getDrawable(R.drawable.header_shadow).mutate();
            shadow[1] = (BitmapDrawable) getContext().getResources().getDrawable(R.drawable.header_shadow_reverse).mutate();
            shadow[0].setAlpha(0);
            shadow[1].setAlpha(0);
            shadow[0].setCallback(this);
            shadow[1].setCallback(this);

            contentScrollView = new ScrollView(getContext()) {
                @Override
                protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
                    boolean result = super.drawChild(canvas, child, drawingTime);
                    if (shadow[0].getPaint().getAlpha() != 0) {
                        shadow[0].setBounds(0, getScrollY(), getMeasuredWidth(), getScrollY() + dp(3));
                        shadow[0].draw(canvas);
                    }
                    if (shadow[1].getPaint().getAlpha() != 0) {
                        shadow[1].setBounds(0, getScrollY() + getMeasuredHeight() - dp(3), getMeasuredWidth(), getScrollY() + getMeasuredHeight());
                        shadow[1].draw(canvas);
                    }
                    return result;
                }
            };
            contentScrollView.setVerticalScrollBarEnabled(false);
            AndroidUtilities.setScrollViewEdgeEffectColor(contentScrollView, getThemedColor(Theme.key_dialogScrollGlow));
            containerView.addView(contentScrollView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 0));

            scrollContainer = new LinearLayout(getContext());
            scrollContainer.setOrientation(LinearLayout.VERTICAL);
            contentScrollView.addView(scrollContainer, new ScrollView.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }

        messageTextView = new EffectsTextView(getContext());
        NotificationCenter.listenEmojiLoading(messageTextView);
        messageTextView.setTextColor(lastMessageTextColor = getThemedColor(topAnimationIsNew ? Theme.key_windowBackgroundWhiteGrayText : Theme.key_dialogTextBlack)); // re-applied in updateThemeColors unless customTextColor
        messageTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        messageTextView.setMovementMethod(new AndroidUtilities.LinkMovementMethodMy());
        ThemeBind.linkTextColor(messageTextView, Theme.key_dialogTextLink, themedColors);
        if (!messageTextViewClickable) {
            messageTextView.setClickable(false);
            messageTextView.setEnabled(false);
        }
        messageTextView.setGravity((topAnimationIsNew ? Gravity.CENTER_HORIZONTAL : LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP);
        if (progressViewStyle == ALERT_TYPE_LOADING) {
            containerView.addView(messageTextView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, 24, title == null ? 19 : 0, 24, 20));

            lineProgressView = new LineProgressView(getContext());
            lineProgressView.setProgress(currentProgress / 100.0f, false);
            lineProgressView.setProgressColor(getThemedColor(Theme.key_dialogLineProgress));
            lineProgressView.setBackColor(getThemedColor(Theme.key_dialogLineProgressBackground));
            containerView.addView(lineProgressView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 4, Gravity.LEFT | Gravity.CENTER_VERTICAL, 24, 0, 24, 0));

            lineProgressViewPercent = new TextView(getContext());
            lineProgressViewPercent.setTypeface(AndroidUtilities.bold());
            lineProgressViewPercent.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP);
            ThemeBind.textColor(lineProgressViewPercent, Theme.key_dialogTextGray2, themedColors);
            lineProgressViewPercent.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            containerView.addView(lineProgressViewPercent, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, 23, 4, 23, 24));
            updateLineProgressTextView();
        } else if (progressViewStyle == ALERT_TYPE_SPINNER) {
            setCanceledOnTouchOutside(false);
            setCancelable(false);

            progressViewContainer = new FrameLayout(getContext());
            backgroundColor = getThemedColor(backgroundColorKey = Theme.key_dialog_inlineProgressBackground);
            // With M3 indicators use a circular card with padding around the 43dp spinner.
            final boolean m3spinnerCard = zxc.iconic.xenon.NekoConfig.wavyEnabled;
            final int spinnerCardSize = m3spinnerCard ? dp(56) : dp(86);
            if (!(blurredBackground && !blurredNativeBackground)) {
                progressViewContainer.setBackgroundDrawable(Theme.createRoundRectDrawable(m3spinnerCard ? spinnerCardSize / 2 : dp(18), backgroundColor));
            }
            containerView.addView(progressViewContainer, LayoutHelper.createLinear(spinnerCardSize, spinnerCardSize, Gravity.CENTER));

            ImageView progressView = new ImageView(getContext());
            progressView.setImageDrawable(new CircularProgressDrawable(dp(9), AndroidUtilities.dp(0.2f), getThemedColor(Theme.key_dialog_inlineProgress)));
            progressViewContainer.addView(progressView, LayoutHelper.createFrame(43, 43, Gravity.CENTER));
        } else {
            if (aboveMessageView != null) {
                scrollContainer.addView(aboveMessageView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 22, 4, 22, 12));
            }
            scrollContainer.addView(messageTextView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (topAnimationIsNew ? Gravity.CENTER_HORIZONTAL : LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, 24, 0, 24, customView != null || items != null ? customViewOffset : 0));
            if (bottomView != null) {
                scrollContainer.addView(bottomView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 22, 12, 22, 0));
            }
        }
        if (!TextUtils.isEmpty(message)) {
            messageTextView.setText(message);
            messageTextView.setVisibility(View.VISIBLE);
        } else {
            messageTextView.setVisibility(View.GONE);
        }

        if (items != null) {
            for (int a = 0; a < items.length; a++) {
                if (items[a] == null) {
                    continue;
                }
                AlertDialogCell cell = new AlertDialogCell(getContext(), resourcesProvider);
                cell.setTextAndIcon(items[a], itemIcons != null ? itemIcons[a] : 0);
                cell.setTag(a);
                itemViews.add(cell);
                scrollContainer.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));
                cell.setOnClickListener(v -> {
                    if (onClickListener != null) {
                        onClickListener.onClick(AlertDialog.this, (Integer) v.getTag());
                    }
                    dismiss();
                });
            }
        }
        if (customView != null) {
            if (customView.getParent() != null) {
                ViewGroup viewGroup = (ViewGroup) customView.getParent();
                viewGroup.removeView(customView);
            }
            scrollContainer.addView(customView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, customViewHeight));
        }
        if (hasButtons) {
            if (!verticalButtons) {
                int buttonsWidth = 0;
                TextPaint paint = new TextPaint();
                paint.setTextSize(dp(16));
                paint.setTypeface(AndroidUtilities.bold());
                if (positiveButtonText != null) {
                    if (buttonsWidth > 0) buttonsWidth += dp(8);
                    buttonsWidth += paint.measureText(positiveButtonText, 0, positiveButtonText.length()) + dp(12 + 12);
                }
                if (negativeButtonText != null) {
                    if (buttonsWidth > 0) buttonsWidth += dp(8);
                    buttonsWidth += paint.measureText(negativeButtonText, 0, negativeButtonText.length()) + dp(12 + 12);
                }
                if (negative2ButtonText != null) {
                    if (buttonsWidth > 0) buttonsWidth += dp(8);
                    buttonsWidth += paint.measureText(negative2ButtonText, 0, negative2ButtonText.length()) + dp(12 + 12);
                }
                if (neutralButtonText != null) {
                    if (buttonsWidth > 0) buttonsWidth += dp(8);
                    buttonsWidth += paint.measureText(neutralButtonText, 0, neutralButtonText.length()) + dp(12 + 12);
                }
                if (buttonsWidth > AndroidUtilities.displaySize.x - dp(64)) {
                    if (twoRowsButtonsWhenNeeded
                            && positiveButtonText != null && negativeButtonText != null
                            && negative2ButtonText != null && neutralButtonText != null) {
                        buttonsInTwoRows = true;
                    } else {
                        verticalButtons = true;
                    }
                }
            }
            if (verticalButtons) {
                LinearLayout linearLayout = new LinearLayout(getContext());
                linearLayout.setOrientation(LinearLayout.VERTICAL);
                buttonsLayout = linearLayout;
            } else {
                buttonsLayout = new FrameLayout(getContext()) {
                    @Override
                    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                        int count = getChildCount();
                        View positiveButton = null;
                        int width = right - left;
                        if (buttonsInTwoRows) {
                            final View change = findViewWithTag(BUTTON_NEUTRAL);
                            final View delete = findViewWithTag(BUTTON_NEGATIVE_2);
                            final View cancel = findViewWithTag(BUTTON_NEGATIVE);
                            final View ok = findViewWithTag(BUTTON_POSITIVE);
                            final int start = getPaddingLeft();
                            final int end = width - getPaddingRight();
                            final int columnWidth = Math.max(0, (end - start - dp(8)) / 2);
                            final int firstX = LocaleController.isRTL ? end - columnWidth : start;
                            final int secondX = LocaleController.isRTL ? start : end - columnWidth;
                            final int firstY = getPaddingTop();
                            final int secondY = firstY + dp(44);
                            if (change != null) change.layout(firstX, firstY, firstX + columnWidth, firstY + dp(40));
                            if (delete != null) delete.layout(secondX, firstY, secondX + columnWidth, firstY + dp(40));
                            if (cancel != null) cancel.layout(firstX, secondY, firstX + columnWidth, secondY + dp(40));
                            if (ok != null) ok.layout(secondX, secondY, secondX + columnWidth, secondY + dp(40));
                            return;
                        }
                        for (int a = 0; a < count; a++) {
                            View child = getChildAt(a);
                            Integer tag = (Integer) child.getTag();
                            if (tag != null) {
                                if (tag == Dialog.BUTTON_POSITIVE) {
                                    positiveButton = child;
                                    if (LocaleController.isRTL) {
                                        child.layout(getPaddingLeft(), getPaddingTop(), getPaddingLeft() + child.getMeasuredWidth(), getPaddingTop() + child.getMeasuredHeight());
                                    } else {
                                        child.layout(width - getPaddingRight() - child.getMeasuredWidth(), getPaddingTop(), width - getPaddingRight(), getPaddingTop() + child.getMeasuredHeight());
                                    }
                                } else if (tag == Dialog.BUTTON_NEGATIVE) {
                                    if (LocaleController.isRTL) {
                                        int x = getPaddingLeft();
                                        if (positiveButton != null) {
                                            x += positiveButton.getMeasuredWidth() + dp(8);
                                        }
                                        child.layout(x, getPaddingTop(), x + child.getMeasuredWidth(), getPaddingTop() + child.getMeasuredHeight());
                                    } else {
                                        int x = width - getPaddingRight() - child.getMeasuredWidth();
                                        if (positiveButton != null) {
                                            x -= positiveButton.getMeasuredWidth() + dp(8);
                                        }
                                        child.layout(x, getPaddingTop(), x + child.getMeasuredWidth(), getPaddingTop() + child.getMeasuredHeight());
                                    }
                                } else if (tag == AlertDialog.BUTTON_NEGATIVE_2) {
                                    final View neutral = findViewWithTag(Dialog.BUTTON_NEUTRAL);
                                    if (LocaleController.isRTL) {
                                        final int x = neutral == null
                                            ? width - getPaddingRight() - child.getMeasuredWidth()
                                            : neutral.getLeft() - dp(8) - child.getMeasuredWidth();
                                        child.layout(x, getPaddingTop(), x + child.getMeasuredWidth(), getPaddingTop() + child.getMeasuredHeight());
                                    } else {
                                        final int x = neutral == null
                                            ? getPaddingLeft()
                                            : neutral.getRight() + dp(8);
                                        child.layout(x, getPaddingTop(), x + child.getMeasuredWidth(), getPaddingTop() + child.getMeasuredHeight());
                                    }
                                } else if (tag == Dialog.BUTTON_NEUTRAL) {
                                    if (LocaleController.isRTL) {
                                        child.layout(width - getPaddingRight() - child.getMeasuredWidth(), getPaddingTop(), width - getPaddingRight(), getPaddingTop() + child.getMeasuredHeight());
                                    } else {
                                        child.layout(getPaddingLeft(), getPaddingTop(), getPaddingLeft() + child.getMeasuredWidth(), getPaddingTop() + child.getMeasuredHeight());
                                    }
                                }
                            } else {
                                int w = child.getMeasuredWidth();
                                int h = child.getMeasuredHeight();
                                int l;
                                int t;
                                if (positiveButton != null) {
                                    l = positiveButton.getLeft() + (positiveButton.getMeasuredWidth() - w) / 2;
                                    t = positiveButton.getTop() + (positiveButton.getMeasuredHeight() - h) / 2;
                                } else {
                                    l = t = 0;
                                }
                                child.layout(l, t, l + w, t + h);
                            }
                        }
                    }

                    @Override
                    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                        super.onMeasure(widthMeasureSpec, heightMeasureSpec);

                        int totalWidth = 0;
                        int availableWidth = getMeasuredWidth() - getPaddingLeft() - getPaddingRight();
                        int count = getChildCount();
                        if (buttonsInTwoRows) {
                            final int childWidth = Math.max(0, (availableWidth - dp(8)) / 2);
                            for (int a = 0; a < count; a++) {
                                final View child = getChildAt(a);
                                if (child.getTag() != null) {
                                    child.measure(
                                        MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY),
                                        MeasureSpec.makeMeasureSpec(dp(40), MeasureSpec.EXACTLY));
                                }
                            }
                            return;
                        }
                        for (int a = 0; a < count; a++) {
                            View child = getChildAt(a);
                            if (child instanceof TextView && child.getTag() != null) {
                                totalWidth += child.getMeasuredWidth();
                            }
                        }
                        if (totalWidth > availableWidth) {
                            View negative = findViewWithTag(BUTTON_NEGATIVE);
                            View negative2 = findViewWithTag(BUTTON_NEGATIVE_2);
                            View neutral = findViewWithTag(BUTTON_NEUTRAL);
                            if (negative != null && neutral != null) {
                                if (negative.getMeasuredWidth() < neutral.getMeasuredWidth()) {
                                    neutral.measure(MeasureSpec.makeMeasureSpec(neutral.getMeasuredWidth() - (totalWidth - availableWidth), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(neutral.getMeasuredHeight(), MeasureSpec.EXACTLY));
                                } else {
                                    negative.measure(MeasureSpec.makeMeasureSpec(negative.getMeasuredWidth() - (totalWidth - availableWidth), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(negative.getMeasuredHeight(), MeasureSpec.EXACTLY));
                                }
                            } else if (negative2 != null && neutral != null) {
                                if (negative2.getMeasuredWidth() < neutral.getMeasuredWidth()) {
                                    neutral.measure(MeasureSpec.makeMeasureSpec(neutral.getMeasuredWidth() - (totalWidth - availableWidth), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(neutral.getMeasuredHeight(), MeasureSpec.EXACTLY));
                                } else {
                                    negative2.measure(MeasureSpec.makeMeasureSpec(negative2.getMeasuredWidth() - (totalWidth - availableWidth), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(negative2.getMeasuredHeight(), MeasureSpec.EXACTLY));
                                }
                            }
                        }
                    }
                };
            }
            if (bottomView != null) {
                buttonsLayout.setPadding(dp(16), 0, dp(16), dp(4));
                buttonsLayout.setTranslationY(-dp(6));
            } else {
                buttonsLayout.setPadding(dp(8), dp(8), dp(8), dp(8));
            }
            containerView.addView(buttonsLayout, LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT, buttonsInTwoRows ? 96 : 52));
            if (topAnimationIsNew) {
                buttonsLayout.setTranslationY(-dp(8));
            }

            if (positiveButtonText != null) {
                TextViewWithLoading textView = new TextViewWithLoading(getContext()) {
                    @Override
                    public void setEnabled(boolean enabled) {
                        super.setEnabled(enabled);
                        setAlpha(enabled ? 1.0f : 0.5f);
                    }

                    @Override
                    public void setTextColor(int color) {
                        super.setTextColor(color);
                        setBackground(Theme.getRoundRectSelectorDrawable(dp(20), color));
                    }
                };
                textView.setMinWidth(dp(64));
                textView.setTag(Dialog.BUTTON_POSITIVE);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                ThemeBind.textColor(textView, dialogButtonColorKey, themedColors);
                textView.setGravity(Gravity.CENTER);
                textView.setTypeface(AndroidUtilities.bold());
                textView.setText(positiveButtonText);
                textView.setBackground(Theme.getRoundRectSelectorDrawable(dp(20), getThemedColor(dialogButtonColorKey)));
                textView.setPadding(dp(12), 0, dp(12), 0);
                if (verticalButtons) {
                    buttonsLayout.addView(textView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40, Gravity.FILL_HORIZONTAL));
                } else {
                    buttonsLayout.addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 40, Gravity.TOP | Gravity.RIGHT));
                }
                textView.setOnClickListener(v -> {
                    if (textView.isLoading()) return;
                    if (positiveButtonListener != null) {
                        positiveButtonListener.onClick(AlertDialog.this, Dialog.BUTTON_POSITIVE);
                    }
                    if (dismissDialogByButtons) {
                        dismiss();
                    }
                });
            }

            if (negativeButtonText != null) {
                TextViewWithLoading textView = new TextViewWithLoading(getContext()) {
                    @Override
                    public void setEnabled(boolean enabled) {
                        super.setEnabled(enabled);
                        setAlpha(enabled ? 1.0f : 0.5f);
                    }

                    @Override
                    public void setTextColor(int color) {
                        super.setTextColor(color);
                        setBackground(Theme.getRoundRectSelectorDrawable(dp(20), color));
                    }
                };
                textView.setMinWidth(dp(64));
                textView.setTag(Dialog.BUTTON_NEGATIVE);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                ThemeBind.textColor(textView, dialogButtonColorKey, themedColors);
                textView.setGravity(Gravity.CENTER);
                textView.setTypeface(AndroidUtilities.bold());
                textView.setEllipsize(TextUtils.TruncateAt.END);
                textView.setSingleLine(true);
                textView.setText(negativeButtonText.toString());
                textView.setBackground(Theme.getRoundRectSelectorDrawable(dp(20), getThemedColor(dialogButtonColorKey)));
                textView.setPadding(dp(12), 0, dp(12), 0);
                if (verticalButtons) {
                    buttonsLayout.addView(textView, 0, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40, Gravity.FILL_HORIZONTAL));
                } else {
                    buttonsLayout.addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 40, Gravity.TOP | Gravity.RIGHT));
                }
                textView.setOnClickListener(v -> {
                    if (textView.isLoading()) return;
                    if (negativeButtonListener != null) {
                        negativeButtonListener.onClick(AlertDialog.this, Dialog.BUTTON_NEGATIVE);
                    }
                    if (dismissDialogByButtons) {
                        cancel();
                    }
                });
            }

            if (neutralButtonText != null) {
                TextViewWithLoading textView = new TextViewWithLoading(getContext()) {
                    @Override
                    public void setEnabled(boolean enabled) {
                        super.setEnabled(enabled);
                        setAlpha(enabled ? 1.0f : 0.5f);
                    }

                    @Override
                    public void setTextColor(int color) {
                        super.setTextColor(color);
                        setBackground(Theme.getRoundRectSelectorDrawable(dp(20), color));
                    }
                };
                textView.setMinWidth(dp(64));
                textView.setTag(Dialog.BUTTON_NEUTRAL);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                ThemeBind.textColor(textView, dialogButtonColorKey, themedColors);
                textView.setGravity(Gravity.CENTER);
                textView.setTypeface(AndroidUtilities.bold());
                textView.setEllipsize(TextUtils.TruncateAt.END);
                textView.setSingleLine(true);
                textView.setText(neutralButtonText.toString());
                textView.setBackground(Theme.getRoundRectSelectorDrawable(dp(20), getThemedColor(dialogButtonColorKey)));
                textView.setPadding(dp(12), 0, dp(12), 0);
                if (verticalButtons) {
                    buttonsLayout.addView(textView, 1, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40, Gravity.FILL_HORIZONTAL));
                } else {
                    buttonsLayout.addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 40, Gravity.TOP | Gravity.LEFT));
                }
                textView.setOnClickListener(v -> {
                    if (textView.isLoading()) return;
                    if (neutralButtonListener != null) {
                        neutralButtonListener.onClick(AlertDialog.this, Dialog.BUTTON_NEGATIVE);
                    }
                    if (dismissDialogByButtons) {
                        dismiss();
                    }
                });
            }

            if (negative2ButtonText != null) {
                TextViewWithLoading textView = new TextViewWithLoading(getContext()) {
                    @Override
                    public void setEnabled(boolean enabled) {
                        super.setEnabled(enabled);
                        setAlpha(enabled ? 1.0f : 0.5f);
                    }

                    @Override
                    public void setTextColor(int color) {
                        super.setTextColor(color);
                        setBackgroundDrawable(Theme.getRoundRectSelectorDrawable(dp(20), color));
                    }
                };
                textView.setMinWidth(dp(64));
                textView.setTag(AlertDialog.BUTTON_NEGATIVE_2);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                ThemeBind.textColor(textView, dialogButtonColorKey, themedColors);
                textView.setGravity(Gravity.CENTER);
                textView.setTypeface(AndroidUtilities.bold());
                textView.setEllipsize(TextUtils.TruncateAt.END);
                textView.setSingleLine(true);
                textView.setText(negative2ButtonText.toString());
                textView.setBackground(Theme.getRoundRectSelectorDrawable(dp(20), getThemedColor(dialogButtonColorKey)));
                textView.setPadding(dp(12), 0, dp(12), 0);
                if (verticalButtons) {
                    buttonsLayout.addView(textView, 0, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40, Gravity.FILL_HORIZONTAL));
                } else {
                    buttonsLayout.addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 40, Gravity.TOP | Gravity.RIGHT));
                }
                textView.setOnClickListener(v -> {
                    if (textView.isLoading()) return;
                    if (negative2ButtonListener != null) {
                        negative2ButtonListener.onClick(AlertDialog.this, Dialog.BUTTON_NEGATIVE);
                    }
                    if (dismissDialogByButtons) {
                        cancel();
                    }
                });
            }

            if (verticalButtons) {
                for (int i = 1; i < buttonsLayout.getChildCount(); i++) {
                    ((ViewGroup.MarginLayoutParams) buttonsLayout.getChildAt(i).getLayoutParams()).topMargin = dp(6);
                }
            }
        }

        Window window = getWindow();
        WindowManager.LayoutParams params = new WindowManager.LayoutParams();
        params.copyFrom(window.getAttributes());
        if (needStarsBalance) {
            // a fixed fullscreen frame: with WRAP_CONTENT the window was resized after the first layout
            // (see the width check in AlertDialogView.onMeasure) and the system animated it moving to the center
            params.width = WindowManager.LayoutParams.MATCH_PARENT;
            params.height = WindowManager.LayoutParams.MATCH_PARENT;
            params.flags |= WindowManager.LayoutParams.FLAG_FULLSCREEN;
            lastScreenWidth = AndroidUtilities.displaySize.x;
            containerView.getLayoutParams().width = getDialogWidth();

            window.setWindowAnimations(R.style.DialogNoAnimation);
        } else if (progressViewStyle == ALERT_TYPE_SPINNER) {
            params.width = WindowManager.LayoutParams.MATCH_PARENT;
        } else {
            if (dimEnabled && !dimCustom) {
                params.dimAmount = dimAlpha;
                params.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            } else {
                params.dimAmount = 0f;
                params.flags ^= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            }

            lastScreenWidth = AndroidUtilities.displaySize.x;
            params.width = getDialogWidth();
        }
        if (customView == null || !checkFocusable || !canTextInput(customView)) {
            params.flags |= WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        } else {
            params.flags &= ~WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        }
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
        }

        if (blurredBackground) {
            if (supportsNativeBlur()) {
                if (progressViewStyle == ALERT_TYPE_MESSAGE) {
                    blurredNativeBackground = true;
                    window.setBackgroundBlurRadius(50);
                    float rad = dp(12);
                    ShapeDrawable shapeDrawable = new ShapeDrawable(new RoundRectShape(new float[]{rad, rad, rad, rad, rad, rad, rad, rad}, null, null));
                    shapeDrawable.getPaint().setColor(ColorUtils.setAlphaComponent(backgroundColor, (int) (blurAlpha * 255)));
                    window.setBackgroundDrawable(shapeDrawable);
                    if (blurBehind) {
                        params.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                        params.setBlurBehindRadius(20);
                    }
                }
            } else {
                AndroidUtilities.makeGlobalBlurBitmap(bitmap -> {
                    if (bitmap == null) {
                        return;
                    }
                    if (blurPaint == null) {
                        blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    }
                    blurBitmap = bitmap;
                    blurShader = new BitmapShader(blurBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                    blurPaint.setShader(blurShader);
                    blurMatrix = new Matrix();
                    blurMatrix.postScale(8f, 8f);
                    blurMatrix.postTranslate(-containerViewLocation[0], -containerViewLocation[1]);
                    blurShader.setLocalMatrix(blurMatrix);
                    containerView.invalidate();
                }, 8);
            }
        }

        window.setAttributes(params);

        return rootView;
    }

    @NonNull
    public Browser.Progress makeButtonLoading(int type) {
        return makeButtonLoading(type, true, true);
    }

    public Browser.Progress makeButtonLoading(int type, boolean dismissWhenEnd, boolean clearDismissDialogByButtons) {
        final View button = getButton(type);
        if (clearDismissDialogByButtons) {
            dismissDialogByButtons = false;
        }
        return new Browser.Progress(() -> {
            if (button instanceof TextViewWithLoading) {
                ((TextViewWithLoading) button).setLoading(true, true);
            }
        }, () -> {
            if (button instanceof TextViewWithLoading) {
                ((TextViewWithLoading) button).setLoading(false, true);
            }
            if (dismissWhenEnd) {
                dismiss();
            }
        });
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        org.telegram.ui.Components.IosPopupOpener.registerWindow(getWindow());
        super.onCreate(savedInstanceState);
        inflateContent(true);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.emojiLoaded);
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        if (onBackButtonListener != null) {
            onBackButtonListener.onClick(AlertDialog.this, AlertDialog.BUTTON_NEGATIVE);
        }
    }

    public void setFocusable(boolean value) {
        if (focusable == value) {
            return;
        }
        focusable = value;
        Window window = getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        if (focusable) {
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
            params.flags &=~ WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        } else {
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
            params.flags |= WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        }
        window.setAttributes(params);
    }

    public void setBackgroundColor(int color) {
        backgroundColorKey = -1;
        backgroundColor = color;
        if (shadowDrawable != null) {
            shadowDrawable.setColorFilter(new PorterDuffColorFilter(backgroundColor, PorterDuff.Mode.MULTIPLY));
        }
    }

    private boolean customTextColor;

    public void setTextColor(int color) {
        customTextColor = true;
        if (titleTextView != null) {
            titleTextView.setTextColor(color);
        }
        if (messageTextView != null) {
            messageTextView.setTextColor(color);
        }
    }

    public void setTextSize(int titleSizeDp, int messageSizeDp) {
        if (titleTextView != null) {
            titleTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, titleSizeDp);
        }
        if (messageTextView != null) {
            messageTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, messageSizeDp);
        }
    }

    public void setMessageLineSpacing(float spaceDp) {
        if (messageTextView != null) {
            messageTextView.setLineSpacing(dp(spaceDp), 1.0f);
        }
    }

    public void showCancelAlert() {
        if (!canCacnel || cancelDialog != null) {
            return;
        }
        Builder builder = new Builder(getContext(), resourcesProvider);
        builder.setTitle(LocaleController.getString(R.string.StopLoadingTitle));
        builder.setMessage(LocaleController.getString(R.string.StopLoading));
        builder.setPositiveButton(LocaleController.getString(R.string.WaitMore), null);
        builder.setNegativeButton(LocaleController.getString(R.string.Stop), (dialogInterface, i) -> {
            if (onCancelListener != null) {
                onCancelListener.onCancel(AlertDialog.this);
            }
            dismiss();
        });
        builder.setOnDismissListener(dialog -> cancelDialog = null);
        try {
            cancelDialog = builder.show();
        } catch (Exception ignore) {

        }
    }

    private void runShadowAnimation(final int num, final boolean show) {
        if (show && !shadowVisibility[num] || !show && shadowVisibility[num]) {
            shadowVisibility[num] = show;
            if (shadowAnimation[num] != null) {
                shadowAnimation[num].cancel();
            }
            shadowAnimation[num] = new AnimatorSet();
            if (shadow[num] != null) {
                shadowAnimation[num].playTogether(ObjectAnimator.ofInt(shadow[num], "alpha", show ? 255 : 0));
            }
            shadowAnimation[num].setDuration(150);
            shadowAnimation[num].addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (shadowAnimation[num] != null && shadowAnimation[num].equals(animation)) {
                        shadowAnimation[num] = null;
                    }
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    if (shadowAnimation[num] != null && shadowAnimation[num].equals(animation)) {
                        shadowAnimation[num] = null;
                    }
                }
            });
            try {
                shadowAnimation[num].start();
            } catch (Exception e) {
                FileLog.e(e);
            }

        }
    }

    public void setDismissDialogByButtons(boolean value) {
        dismissDialogByButtons = value;
    }

    public void setProgress(int progress) {
        currentProgress = progress;
        if (lineProgressView != null) {
            lineProgressView.setProgress(progress / 100.0f, true);
            updateLineProgressTextView();
        }
    }

    private void updateLineProgressTextView() {
        lineProgressViewPercent.setText(String.format("%d%%", currentProgress));
    }

    public void setCanCancel(boolean value) {
        canCacnel = value;
    }

    private boolean canTextInput(View v) {
        if (v.onCheckIsTextEditor()) {
            return true;
        }
        if (!(v instanceof ViewGroup)) {
            return false;
        }
        ViewGroup vg = (ViewGroup) v;
        int i = vg.getChildCount();
        while (i > 0) {
            i--;
            v = vg.getChildAt(i);
            if (canTextInput(v)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.emojiLoaded) {
            if (messageTextView != null) {
                messageTextView.invalidate();
            }
        }
    }

    public void dismissUnless(long minDuration) {
        long currentShowDuration = System.currentTimeMillis() - shownAt;
        if (currentShowDuration < minDuration) {
            AndroidUtilities.runOnUIThread(this::dismiss, currentShowDuration - minDuration);
        } else {
            dismiss();
        }
    }

    private boolean dismissed;
    public boolean isDismissed() {
        return dismissed;
    }

    @Override
    public void dismiss() {
        if (overridenDissmissListener != null) {
            Utilities.Callback<Runnable> listener = overridenDissmissListener;
            overridenDissmissListener = null;
            listener.run(this::dismiss);
            return;
        }
        if (dismissed) return;
        dismissed = true;
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.emojiLoaded);
        if (onDismissListener != null) {
            onDismissListener.onDismiss(this);
        }
        if (cancelDialog != null) {
            cancelDialog.dismiss();
        }
        try {
            super.dismiss();
        } catch (Throwable ignore) {

        }
        AndroidUtilities.cancelRunOnUIThread(showRunnable);

        if (blurShader != null && blurBitmap != null) {
            blurBitmap.recycle();
            blurShader = null;
            blurPaint = null;
            blurBitmap = null;
        }
    }

    @Override
    public void setCanceledOnTouchOutside(boolean cancel) {
        super.setCanceledOnTouchOutside(cancel);
    }

    public void setTopImage(int resId, int backgroundColor) {
        topResId = resId;
        topBackgroundColor = backgroundColor;
        topBackgroundColorKey = -1;
    }

    public void setTopAnimation(int resId, int backgroundColor) {
        setTopAnimation(resId, 94, backgroundColor);
    }
    public void setTopAnimation(int resId, int size, int backgroundColor) {
        topAnimationId = resId;
        topAnimationSize = size;
        topBackgroundColor = backgroundColor;
        topBackgroundColorKey = -1;
    }

    public void setTopHeight(int value) {
        topHeight = value;
    }

    public void setTopImage(Drawable drawable, int backgroundColor) {
        topDrawable = drawable;
        topBackgroundColor = backgroundColor;
        topBackgroundColorKey = -1;
    }

    public void setTitle(CharSequence text) {
        title = text;
        if (titleTextView != null) {
            titleTextView.setText(text);
        }
    }

    public void setSecondTitle(CharSequence text) {
        secondTitle = text;
    }

    public void setPositiveButton(CharSequence text, final OnButtonClickListener listener) {
        positiveButtonText = text;
        positiveButtonListener = listener;
    }

    public void setNegativeButton(CharSequence text, final OnButtonClickListener listener) {
        negativeButtonText = text;
        negativeButtonListener = listener;
    }

    public void setNeutralButton(CharSequence text, final OnButtonClickListener listener) {
        neutralButtonText = text;
        neutralButtonListener = listener;
    }

    public void setItemColor(int item, int color, int icon) {
        if (item < 0 || item >= itemViews.size()) {
            return;
        }
        AlertDialogCell cell = itemViews.get(item);
        cell.textView.setTextColor(color);
        cell.imageView.setColorFilter(new PorterDuffColorFilter(icon, PorterDuff.Mode.MULTIPLY));
    }

    public int getItemsCount() {
        return itemViews.size();
    }

    public void setMessage(CharSequence text) {
        message = text;
        if (messageTextView != null) {
            if (!TextUtils.isEmpty(message)) {
                messageTextView.setText(message);
                messageTextView.setVisibility(View.VISIBLE);
            } else {
                messageTextView.setVisibility(View.GONE);
            }
        }
    }

    public void setMessageTextViewClickable(boolean value) {
        messageTextViewClickable = value;
    }

    public void setButton(int type, CharSequence text, final OnButtonClickListener listener) {
        switch (type) {
            case BUTTON_NEUTRAL:
                neutralButtonText = text;
                neutralButtonListener = listener;
                break;
            case BUTTON_NEGATIVE:
                negativeButtonText = text;
                negativeButtonListener = listener;
                break;
            case BUTTON_NEGATIVE_2:
                negative2ButtonText = text;
                negative2ButtonListener = listener;
                break;
            case BUTTON_POSITIVE:
                positiveButtonText = text;
                positiveButtonListener = listener;
                break;
        }
    }

    public View getButton(int type) {
        if (buttonsLayout != null) {
            return buttonsLayout.findViewWithTag(type);
        }
        return null;
    }

    @Override
    public void invalidateDrawable(Drawable who) {
        contentScrollView.invalidate();
        scrollContainer.invalidate();
    }

    @Override
    public void scheduleDrawable(Drawable who, Runnable what, long when) {
        if (contentScrollView != null) {
            contentScrollView.postDelayed(what, when);
        }
    }

    @Override
    public void unscheduleDrawable(Drawable who, Runnable what) {
        if (contentScrollView != null) {
            contentScrollView.removeCallbacks(what);
        }
    }

    @Override
    public void setOnCancelListener(OnCancelListener listener) {
        onCancelListener = listener;
        super.setOnCancelListener(listener);
    }

    public void setPositiveButtonListener(final OnButtonClickListener listener) {
        positiveButtonListener = listener;
    }

    protected int getThemedColor(int key) {
        return Theme.getColor(key, resourcesProvider);
    }

    /**
     * Theme provider for ThemeBind bindings that resolves through getThemedColor() (subclasses override it). A named
     * class held by this dialog (not a lambda): bindings keep it weakly, so it lives exactly as long as the dialog.
     */
    private final Theme.ResourcesProvider themedColors = new ThemedColors();

    private class ThemedColors implements Theme.ResourcesProvider {
        @Override
        public int getColor(int key) {
            return getThemedColor(key);
        }
    }

    public void showDelayed(long delay) {
        AndroidUtilities.cancelRunOnUIThread(showRunnable);
        AndroidUtilities.runOnUIThread(showRunnable, delay);
    }

    public ArrayList<ThemeDescription> getThemeDescriptions() {
        return null;
    }

    public ViewGroup getButtonsLayout() {
        return buttonsLayout;
    }

    public void makeRed(int btn) {
        TextView button = (TextView) getButton(btn);
        if (button != null) {
            ThemeBind.textColor(button, Theme.key_text_RedBold, themedColors);
        }
    }

    public static class Builder {

        private AlertDialog alertDialog;

        protected Builder(AlertDialog alert) {
            alertDialog = alert;
        }

        public Builder(Context context) {
            this(context, null);
        }

        public Builder(Context context, Theme.ResourcesProvider resourcesProvider) {
            this(context, 0, resourcesProvider);
        }

        public Builder(Context context, int progressViewStyle, Theme.ResourcesProvider resourcesProvider) {
            if (context == null) {
                context = AndroidUtilities.findActivity(LaunchActivity.instance);
                if (context == null) context = ApplicationLoader.applicationContext;
            }
            alertDialog = createAlertDialog(context, progressViewStyle, resourcesProvider);
        }

        protected AlertDialog createAlertDialog(Context context, int progressViewStyle, Theme.ResourcesProvider resourcesProvider) {
            return new AlertDialog(context, progressViewStyle, resourcesProvider);
        }

        public Context getContext() {
            return alertDialog.getContext();
        }

        public Builder forceVerticalButtons() {
            alertDialog.verticalButtons = true;
            return this;
        }

        public Builder twoRowsButtonsWhenNeeded() {
            alertDialog.twoRowsButtonsWhenNeeded = true;
            return this;
        }

        public Builder setItems(CharSequence[] items, final OnClickListener onClickListener) {
            alertDialog.items = items;
            alertDialog.onClickListener = onClickListener;
            return this;
        }

        public Builder setCheckFocusable(boolean value) {
            alertDialog.checkFocusable = value;
            return this;
        }

        public Builder setItems(CharSequence[] items, int[] icons, final OnClickListener onClickListener) {
            alertDialog.items = items;
            alertDialog.itemIcons = icons;
            alertDialog.onClickListener = onClickListener;
            return this;
        }

        public Builder setView(View view) {
            return setView(view, LayoutHelper.WRAP_CONTENT);
        }

        public Builder setView(View view, int height) {
            alertDialog.customView = view;
            alertDialog.customViewHeight = height;
            return this;
        }

        public Builder setWidth(int width) {
            alertDialog.customWidth = width;
            return this;
        }

        public Builder aboveMessageView(View view) {
            alertDialog.aboveMessageView = view;
            return this;
        }

        public Builder addBottomView(View view) {
            alertDialog.bottomView = view;
            return this;
        }

        public Builder setTitle(CharSequence title) {
            alertDialog.title = title;
            return this;
        }

        public Builder setSubtitle(CharSequence subtitle) {
            alertDialog.subtitle = subtitle;
            return this;
        }

        @Keep
        public Builder setTopImage(int resId, int backgroundColor) {
            alertDialog.topResId = resId;
            alertDialog.topBackgroundColor = backgroundColor;
            alertDialog.topBackgroundColorKey = -1;
            return this;
        }

        /** see {@link AlertDialog#setTopBackgroundColorKey} */
        public Builder setTopBackgroundColorKey(int key, Theme.ResourcesProvider resourcesProvider) {
            alertDialog.setTopBackgroundColorKey(key, resourcesProvider);
            return this;
        }

        public Builder setTopView(View view) {
            alertDialog.topView = view;
            return this;
        }

        public Builder setDialogButtonColorKey(int key) {
            alertDialog.dialogButtonColorKey = key;
            return this;
        }

        public Builder setTopAnimation(int resId, int size, boolean autoRepeat, int backgroundColor) {
            return setTopAnimation(resId, size, autoRepeat, backgroundColor, null);
        }

        public Builder setTopAnimation(int resId, int size, boolean autoRepeat, int backgroundColor, Map<String, Integer> layerColors) {
            alertDialog.topAnimationId = resId;
            alertDialog.topAnimationSize = size;
            alertDialog.topAnimationAutoRepeat = autoRepeat;
            alertDialog.topBackgroundColor = backgroundColor;
            alertDialog.topBackgroundColorKey = -1;
            alertDialog.topAnimationLayerColors = layerColors;
            return this;
        }

        public Builder setTopAnimationIsNew(boolean isNew) {
            alertDialog.topAnimationIsNew = isNew;
            return this;
        }

        public Builder setTopAnimation(int resId, int backgroundColor) {
            return setTopAnimation(resId, 94, true, backgroundColor);
        }

        public Builder setTopImage(Drawable drawable, int backgroundColor) {
            alertDialog.topDrawable = drawable;
            alertDialog.topBackgroundColor = backgroundColor;
            alertDialog.topBackgroundColorKey = -1;
            return this;
        }

        public Builder setMessage(CharSequence message) {
            alertDialog.message = message;
            return this;
        }

        public Builder setButton(int button, CharSequence text, final OnButtonClickListener listener) {
            switch (button) {
                case BUTTON_NEGATIVE:
                    setNegativeButton(text, listener);
                    return this;
                case BUTTON_NEGATIVE_2:
                    alertDialog.negative2ButtonText = text;
                    alertDialog.negative2ButtonListener = listener;
                    return this;
                case BUTTON_POSITIVE:
                    setPositiveButton(text, listener);
                    return this;
                case BUTTON_NEUTRAL:
                    setNeutralButton(text, listener);
                    return this;
            }
            return this;
        }

        public Builder setPositiveButton(CharSequence text, final OnButtonClickListener listener) {
            alertDialog.positiveButtonText = text;
            alertDialog.positiveButtonListener = listener;
            return this;
        }

        public Builder setNegativeButton(CharSequence text, final OnButtonClickListener listener) {
            alertDialog.negativeButtonText = text;
            alertDialog.negativeButtonListener = listener;
            return this;
        }

        public Builder setNeutralButton(CharSequence text, final OnButtonClickListener listener) {
            alertDialog.neutralButtonText = text;
            alertDialog.neutralButtonListener = listener;
            return this;
        }

        public Builder setOnBackButtonListener(final OnButtonClickListener listener) {
            alertDialog.onBackButtonListener = listener;
            return this;
        }

        public Builder setOnCancelListener(OnCancelListener listener) {
            alertDialog.setOnCancelListener(listener);
            return this;
        }

        public Builder setCustomViewOffset(int offset) {
            alertDialog.customViewOffset = offset;
            return this;
        }

        public Builder setMessageTextViewClickable(boolean value) {
            alertDialog.messageTextViewClickable = value;
            return this;
        }

        public AlertDialog create() {
            return alertDialog;
        }

        private final boolean[] red = new boolean[3];
        private OnDismissListener sheetDismissListener;

        public Builder setOnDismissListener(OnDismissListener onDismissListener) {
            alertDialog.setOnDismissListener(onDismissListener);
            sheetDismissListener = onDismissListener;
            return this;
        }

        public Builder makeRed(int button) {
            int index = (-button) - 1;
            if (index >= 0 && index < red.length) {
                red[index] = true;
            }
            return this;
        }

        public AlertDialog show() {
            if (alertDialog.shouldReplaceWithSheet()) {
                alertDialog.showAsBottomSheetInternal(sheetDismissListener, null, red);
                return alertDialog;
            }
            if (alertDialog.shouldReplaceWithMaterial()) {
                boolean shown = alertDialog.showAsMaterialDialogInternalWithRed(red, sheetDismissListener, null);
                if (shown) return alertDialog;
            }
            alertDialog.show();
            for (int i = 0; i < red.length; i++) {
                if (!red[i]) continue;
                TextView button = (TextView) alertDialog.getButton(-(i + 1));
                if (button != null) {
                    ThemeBind.textColor(button, Theme.key_text_RedBold, alertDialog.themedColors);
                }
            }
            return alertDialog;
        }

        // kept for compatibility, delegate to AlertDialog instance
        private void showAsBottomSheet() {
            alertDialog.showAsBottomSheetInternal(sheetDismissListener, null);
        }

        private void showAsMaterialDialog() {
            alertDialog.showAsMaterialDialogInternal(sheetDismissListener, null);
        }

        public Runnable getDismissRunnable() {
            return alertDialog.dismissRunnable;
        }

        public void setTopViewAspectRatio(float aspectRatio) {
            alertDialog.aspectRatio = aspectRatio;
        }

        public Builder setDimEnabled(boolean dimEnabled) {
            alertDialog.dimEnabled = dimEnabled;
            return this;
        }

        public Builder setDimAlpha(float dimAlpha) {
            alertDialog.dimAlpha = dimAlpha;
            return this;
        }

        public void notDrawBackgroundOnTopView(boolean b) {
            alertDialog.notDrawBackgroundOnTopView = b;
            alertDialog.blurredBackground = false;
        }

        public void setButtonsVertical(boolean vertical) {
            alertDialog.verticalButtons = vertical;
        }

        public Builder setOnPreDismissListener(OnDismissListener onDismissListener) {
            alertDialog.onDismissListener = onDismissListener;
            return this;
        }

        public Builder overrideDismissListener(Utilities.Callback<Runnable> overridenDissmissListener) {
            alertDialog.overridenDissmissListener = overridenDissmissListener;
            return this;
        }

        public Builder setBlurredBackground(boolean b) {
            alertDialog.blurredBackground = b;
            return this;
        }

        public Builder setAdditionalHorizontalPadding(int padding) {
            alertDialog.additioanalHorizontalPadding = padding;
            return this;
        }

        public Builder makeCustomMaxHeight() {
            alertDialog.customMaxHeight = true;
            return this;
        }
    }
}
