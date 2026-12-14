package com.dynapulse.island.ui.island;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dynapulse.island.R;
import com.dynapulse.island.animation.IslandAnimatorController;
import com.dynapulse.island.notification.IslandNotificationData;
import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.prefs.GestureAction;
import com.dynapulse.island.receiver.SystemAlertsMonitor.AlertType;
import com.dynapulse.island.receiver.VolumeBroadcastReceiver;
import com.dynapulse.island.shortcut.AppShortcutManager.AppEntry;
import com.dynapulse.island.timer.TimerStopwatchManager;
import com.dynapulse.island.ui.island.IslandState.ExpandLevel;
import com.dynapulse.island.ui.island.IslandState.IslandMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Pure-black Apple/Shima Dynamic Island floating overlay view.
 * Supports secondary mini-pill, spring expand/collapse, configurable gestures,
 * interactive Music SeekBar, expandable multi-stream Volume drawer, and App Shortcuts.
 */
@SuppressLint("ViewConstructor")
public class DynamicIslandView extends FrameLayout {

    public interface ActionCallback {
        void onIslandSingleTap();
        void onIslandDoubleTap();
        void onIslandLongPress();
        void onSwipeLeft();
        void onSwipeRight();
        void onSwipeDown();
        void onOutsideTapped();
        void onSecondaryPillTapped(IslandMode secondaryMode);

        void onMusicPlayPause();
        void onMusicNext();
        void onMusicPrev();
        void onMusicSeek(long positionMs);
        void onMusicOpenApp();

        void onCallPrimaryAction(IslandNotificationData callData);
        void onCallSecondaryAction(IslandNotificationData callData);

        void onNotificationOpen(IslandNotificationData data);
        void onNotificationDismiss(IslandNotificationData data);
        void onNotificationReply(IslandNotificationData data, String replyText);
        void onNotificationMarkRead(IslandNotificationData data);
        void onRequestInputFocus(boolean focusable);
        void onSearchAppsQuery(String query);
        void onQuickChecklistChanged(String rawChecklist);

        void onTimerToggle(boolean isStopwatch);
        void onTimerReset(boolean isStopwatch);
        void onCycleTimer();

        void onVolumeChangedFromSlider(int streamType, int percent);
        void onVolumeStreamIndexChanged(int streamType, int index);
        void onVolumeMuteToggle(int streamType);
        void onVolumeVibrateToggle();
        void onVolumeOutputClicked();
        void onVolumeStreamsDrawerToggled(boolean open);

        void onToggleFlashlightClicked();
        void onShowShortcutsPanel();
        void onShortcutClicked(AppEntry entry);
        void onOpenMainApp();
    }

    private final ActionCallback callback;
    private final IslandAnimatorController animatorController;
    private final GradientDrawable pillBackground;
    private final GradientDrawable secondaryBgLeft;
    private final GradientDrawable secondaryBgRight;
    private final Handler touchHandler = new Handler(Looper.getMainLooper());
    private final List<View> interactiveChildViews = new ArrayList<>();
    private final int[] tmpLocation = new int[2];
    private final float tapSlopPx;
    private final float swipeThresholdPx;

    private boolean doubleTapActionEnabled = false;
    private boolean hideWhenEmptyEnabled = false;
    private boolean trackingInteractiveChild = false;
    private float downRawX = 0f;
    private float downRawY = 0f;
    private long downTimeMs = 0L;
    private boolean movedBeyondTap = false;
    private boolean longPressFired = false;
    private long lastTapUpMs = 0L;

    private final Runnable longPressRunnable;
    private final Runnable pendingSingleTapRunnable;

    // Secondary pills & outer touch wrapper
    private final View outerWrapper;
    private final View rootPill;
    private final View secondaryPillLeft;
    private final CircularRingView secondaryLeftRing;
    private final ImageView secondaryLeftIcon;
    private final View secondaryPillRight;
    private final CircularRingView secondaryRightRing;
    private final ImageView secondaryRightIcon;

    // Compact views
    private final View compactContainer;
    private final View compactLeftWrapper;
    private final CircularRingView compactProgressRing;
    private final ImageView compactLeftImage;
    private final TextView compactLeftText;
    private final View compactCutoutSpacer;
    private final TextView compactRightText;
    private final ImageView compactRightIcon;
    private final View compactWaveformContainer;
    private final View[] compactWaveformBars;

    // Expanded root + context bar
    private final NestedScrollView expandedScrollContainer;
    private final View expandedScrollInner;
    private final View expandedContextBar;
    private final TextView txtActivityIndicator;
    private final TextView btnContextShortcuts;
    private final TextView btnContextSettings;

    // Music panel
    private final View panelMusic;
    private final ImageView musicAlbumArt;
    private final TextView musicTitle;
    private final TextView musicArtist;
    private final View[] expandedWaveformBars;
    private final TextView musicElapsed;
    private final SeekBar musicSeekBar;
    private final WavyProgressView musicWavyBar;
    private final TextView musicRemaining;
    private final ImageButton btnMusicPrev;
    private final ImageButton btnMusicPlayPause;
    private final ImageButton btnMusicNext;
    private final ImageButton btnMusicOpenApp;

    // Call panel
    private final View panelCall;
    private final ImageView callAvatar;
    private final TextView callSubtitle;
    private final TextView callTitle;
    private final ImageButton btnCallDecline;
    private final ImageButton btnCallAnswer;

    // Navigation panel
    private final View panelNavigation;
    private final ImageView navArrowIcon;
    private final TextView navDistanceText;
    private final TextView navInstructionText;
    private final ImageView navAppIcon;
    private final TextView navEtaText;

    // Timer / Stopwatch panel
    private final View panelTimer;
    private final ImageButton btnTimerCircleToggle;
    private final ImageButton btnTimerCircleReset;
    private final TextView timerLabelText;
    private final TextView timerCountdownText;

    // Charging / Low battery panel
    private final View panelCharging;
    private final CircularRingView chargingRingView;
    private final TextView chargingSessionTime;
    private final TextView chargingStatusLabel;
    private final TextView chargingDetailLabel;
    private final TextView chargingPercentText;
    private final TextView chargingVoltageText;
    private final TextView chargingTempText;
    private final TextView chargingAmpsText;
    private final TextView chargingWattsText;
    private final View btnChargingAction;
    private final ImageView chargingIcon;

    // Volume panel (Shima-style expandable multi-stream card)
    private final View panelVolume;
    private final ImageButton btnVolumeMuteToggle;
    private final TextView volumeStreamLabel;
    private final TextView volumeOutputDevice;
    private final TextView volumePercentText;
    private final TextView btnVolumeExpandStreams;
    private final SeekBar volumeSeekBar;
    private final TextView chipVolMute;
    private final TextView chipVolVibrate;
    private final TextView chipVolOutput;
    private final View volumeStreamsDrawer;
    private final TextView txtStreamMediaVal;
    private final SeekBar seekStreamMedia;
    private final TextView txtStreamRingVal;
    private final SeekBar seekStreamRing;
    private final TextView txtStreamNotifVal;
    private final SeekBar seekStreamNotif;
    private final TextView txtStreamAlarmVal;
    private final SeekBar seekStreamAlarm;
    private final TextView txtVolumeRingerMode;

    // Generic notification / live / connectivity / system alert panel
    private final View panelGenericInfo;
    private final ImageView genericLeftIcon;
    private final ImageView genericAppMiniBadge;
    private final TextView genericTimeLabel;
    private final TextView genericSubLabel;
    private final TextView genericTitle;
    private final TextView genericBody;
    private final View genericRightBadge;
    private final CircularRingView genericRightRing;
    private final ProgressBar genericLiveProgress;
    private final WavyProgressView genericWavyProgress;
    private final View genericActionRow;
    private final TextView btnGenericReply;
    private final TextView btnGenericDismiss;
    private final TextView btnGenericOpen;
    private final View genericReplyBar;
    private final EditText editIslandReply;
    private final TextView btnSendIslandReply;

    // Shortcuts / App Search / Checklist / Barcode panel
    private final View panelShortcuts;
    private final IslandShortcutAdapter shortcutAdapter;
    private final TextView chipShortcutModeApps;
    private final TextView chipShortcutModeNotes;
    private final TextView chipShortcutModePass;
    private final View shortcutsAppsPane;
    private final View shortcutsNotesPane;
    private final View shortcutsBarcodePane;
    private final EditText editAppSearch;
    private final LinearLayout checklistItemsContainer;
    private final EditText editNewChecklistItem;
    private final TextView btnAddChecklistItem;
    private final BarcodeView islandBarcodeView;
    private final TextView txtBarcodeLabel;
    private final TextView btnEditBarcodePass;

    private int shortcutPaneIndex = 0;
    private int expandedTopClearancePx;
    private String lastChecklistRawRendered = "";

    private ExpandLevel expandLevel = ExpandLevel.COMPACT;
    private IslandMode currentMode = IslandMode.IDLE;
    private IslandMode currentSecondaryMode = null;
    private boolean contextBarVisible = false;
    private boolean streamsDrawerOpen = false;

    private IslandNotificationData boundNotif;
    private IslandNotificationData boundCall;
    private boolean currentIsStopwatch = false;
    private int boundVolumeStream = AudioManager.STREAM_MUSIC;
    private long boundMediaDurationMs = 0L;
    private String lastMediaTitle = "";
    private boolean userSeekingMusic = false;
    private boolean userSeekingVolume = false;
    private boolean sysAlertIsFlashlight = false;

    private float currentRadiusPx;
    private long trackedTimerMaxMs = 60_000L;
    private boolean pendingSecondaryReveal = false;
    private boolean pendingSecondaryOnLeft = true;
    private String pendingSecondarySeparation = "teardrop";
    private final int alertStrokePx;

    public DynamicIslandView(
            Context context,
            IslandAnimatorController animatorController,
            ActionCallback callback
    ) {
        super(context);
        this.animatorController = animatorController;
        this.callback = callback;
        this.longPressRunnable = () -> {
            longPressFired = true;
            if (this.callback != null) {
                this.callback.onIslandLongPress();
            }
        };
        this.pendingSingleTapRunnable = () -> {
            if (this.callback != null) {
                this.callback.onIslandSingleTap();
            }
        };
        this.alertStrokePx = Math.max(2, CutoutHelper.dpToPx(context, 2));
        this.tapSlopPx = CutoutHelper.dpToPx(context, 18);
        this.swipeThresholdPx = CutoutHelper.dpToPx(context, 22);

        LayoutInflater.from(context).inflate(R.layout.layout_dynamic_island, this, true);

        outerWrapper = findViewById(R.id.islandOuterWrapper);
        secondaryPillLeft = findViewById(R.id.secondaryPillLeft);
        secondaryLeftRing = findViewById(R.id.secondaryLeftRing);
        secondaryLeftIcon = findViewById(R.id.secondaryLeftIcon);
        secondaryPillRight = findViewById(R.id.secondaryPillRight);
        secondaryRightRing = findViewById(R.id.secondaryRightRing);
        secondaryRightIcon = findViewById(R.id.secondaryRightIcon);

        secondaryBgLeft = makeCircleBg();
        secondaryBgRight = makeCircleBg();
        secondaryPillLeft.setBackground(secondaryBgLeft);
        secondaryPillRight.setBackground(secondaryBgRight);

        rootPill = findViewById(R.id.islandRootPill);
        pillBackground = new GradientDrawable();
        pillBackground.setColor(Color.BLACK);
        pillBackground.setStroke(0, Color.TRANSPARENT);
        currentRadiusPx = CutoutHelper.dpToPx(context, DynaPrefs.DEFAULT_CORNER_RADIUS_DP);
        pillBackground.setCornerRadius(currentRadiusPx);
        rootPill.setBackground(pillBackground);
        animatorController.installOutlineClip(rootPill, currentRadiusPx);

        // Compact
        compactContainer = findViewById(R.id.islandCompactContainer);
        compactLeftWrapper = findViewById(R.id.compactLeftWrapper);
        compactProgressRing = findViewById(R.id.compactProgressRing);
        compactLeftImage = findViewById(R.id.compactLeftImage);
        compactLeftText = findViewById(R.id.compactLeftText);
        compactCutoutSpacer = findViewById(R.id.compactCutoutSpacer);
        compactRightText = findViewById(R.id.compactRightText);
        compactRightIcon = findViewById(R.id.compactRightIcon);
        compactWaveformContainer = findViewById(R.id.compactWaveformContainer);
        compactWaveformBars = new View[]{
                findViewById(R.id.wfBar1),
                findViewById(R.id.wfBar2),
                findViewById(R.id.wfBar3),
                findViewById(R.id.wfBar4),
                findViewById(R.id.wfBar5),
                findViewById(R.id.wfBar6)
        };

        // Expanded root
        expandedScrollContainer = findViewById(R.id.islandExpandedContainer);
        expandedScrollInner = findViewById(R.id.expandedScrollInner);
        expandedContextBar = findViewById(R.id.expandedContextBar);
        txtActivityIndicator = findViewById(R.id.txtActivityIndicator);
        btnContextShortcuts = findViewById(R.id.btnContextShortcuts);
        btnContextSettings = findViewById(R.id.btnContextSettings);

        // Music
        panelMusic = findViewById(R.id.panelMusic);
        musicAlbumArt = findViewById(R.id.musicAlbumArt);
        musicTitle = findViewById(R.id.musicTitle);
        musicArtist = findViewById(R.id.musicArtist);
        expandedWaveformBars = new View[]{
                findViewById(R.id.exWf1),
                findViewById(R.id.exWf2),
                findViewById(R.id.exWf3),
                findViewById(R.id.exWf4),
                findViewById(R.id.exWf5)
        };
        musicElapsed = findViewById(R.id.musicElapsed);
        musicSeekBar = findViewById(R.id.musicSeekBar);
        musicWavyBar = findViewById(R.id.musicWavyBar);
        musicRemaining = findViewById(R.id.musicRemaining);
        btnMusicPrev = findViewById(R.id.btnMusicPrev);
        btnMusicPlayPause = findViewById(R.id.btnMusicPlayPause);
        btnMusicNext = findViewById(R.id.btnMusicNext);
        btnMusicOpenApp = findViewById(R.id.btnMusicOpenApp);

        // Call
        panelCall = findViewById(R.id.panelCall);
        callAvatar = findViewById(R.id.callAvatar);
        callSubtitle = findViewById(R.id.callSubtitle);
        callTitle = findViewById(R.id.callTitle);
        btnCallDecline = findViewById(R.id.btnCallDecline);
        btnCallAnswer = findViewById(R.id.btnCallAnswer);

        // Navigation
        panelNavigation = findViewById(R.id.panelNavigation);
        navArrowIcon = findViewById(R.id.navArrowIcon);
        navDistanceText = findViewById(R.id.navDistanceText);
        navInstructionText = findViewById(R.id.navInstructionText);
        navAppIcon = findViewById(R.id.navAppIcon);
        navEtaText = findViewById(R.id.navEtaText);

        // Timer
        panelTimer = findViewById(R.id.panelTimer);
        btnTimerCircleToggle = findViewById(R.id.btnTimerCircleToggle);
        btnTimerCircleReset = findViewById(R.id.btnTimerCircleReset);
        timerLabelText = findViewById(R.id.timerLabelText);
        timerCountdownText = findViewById(R.id.timerCountdownText);

        // Charging
        panelCharging = findViewById(R.id.panelCharging);
        chargingRingView = findViewById(R.id.chargingRingView);
        chargingSessionTime = findViewById(R.id.chargingSessionTime);
        chargingStatusLabel = findViewById(R.id.chargingStatusLabel);
        chargingDetailLabel = findViewById(R.id.chargingDetailLabel);
        chargingPercentText = findViewById(R.id.chargingPercentText);
        chargingVoltageText = findViewById(R.id.chargingVoltageText);
        chargingTempText = findViewById(R.id.chargingTempText);
        chargingAmpsText = findViewById(R.id.chargingAmpsText);
        chargingWattsText = findViewById(R.id.chargingWattsText);
        btnChargingAction = findViewById(R.id.btnChargingAction);
        chargingIcon = findViewById(R.id.chargingIcon);

        // Volume
        panelVolume = findViewById(R.id.panelVolume);
        btnVolumeMuteToggle = findViewById(R.id.btnVolumeMuteToggle);
        volumeStreamLabel = findViewById(R.id.volumeStreamLabel);
        volumeOutputDevice = findViewById(R.id.volumeOutputDevice);
        volumePercentText = findViewById(R.id.volumePercentText);
        btnVolumeExpandStreams = findViewById(R.id.btnVolumeExpandStreams);
        volumeSeekBar = findViewById(R.id.volumeSeekBar);
        chipVolMute = findViewById(R.id.chipVolMute);
        chipVolVibrate = findViewById(R.id.chipVolVibrate);
        chipVolOutput = findViewById(R.id.chipVolOutput);
        volumeStreamsDrawer = findViewById(R.id.volumeStreamsDrawer);
        txtStreamMediaVal = findViewById(R.id.txtStreamMediaVal);
        seekStreamMedia = findViewById(R.id.seekStreamMedia);
        txtStreamRingVal = findViewById(R.id.txtStreamRingVal);
        seekStreamRing = findViewById(R.id.seekStreamRing);
        txtStreamNotifVal = findViewById(R.id.txtStreamNotifVal);
        seekStreamNotif = findViewById(R.id.seekStreamNotif);
        txtStreamAlarmVal = findViewById(R.id.txtStreamAlarmVal);
        seekStreamAlarm = findViewById(R.id.seekStreamAlarm);
        txtVolumeRingerMode = findViewById(R.id.txtVolumeRingerMode);

        // Generic
        panelGenericInfo = findViewById(R.id.panelGenericInfo);
        genericLeftIcon = findViewById(R.id.genericLeftIcon);
        genericAppMiniBadge = findViewById(R.id.genericAppMiniBadge);
        genericTimeLabel = findViewById(R.id.genericTimeLabel);
        genericSubLabel = findViewById(R.id.genericSubLabel);
        genericTitle = findViewById(R.id.genericTitle);
        genericBody = findViewById(R.id.genericBody);
        genericRightBadge = findViewById(R.id.genericRightBadge);
        genericRightRing = findViewById(R.id.genericRightRing);
        genericLiveProgress = findViewById(R.id.genericLiveProgress);
        genericWavyProgress = findViewById(R.id.genericWavyProgress);
        genericActionRow = findViewById(R.id.genericActionRow);
        btnGenericReply = findViewById(R.id.btnGenericReply);
        btnGenericDismiss = findViewById(R.id.btnGenericDismiss);
        btnGenericOpen = findViewById(R.id.btnGenericOpen);
        genericReplyBar = findViewById(R.id.genericReplyBar);
        editIslandReply = findViewById(R.id.editIslandReply);
        btnSendIslandReply = findViewById(R.id.btnSendIslandReply);

        // Shortcuts / App Search / Checklist / Barcode
        panelShortcuts = findViewById(R.id.panelShortcuts);
        chipShortcutModeApps = findViewById(R.id.chipShortcutModeApps);
        chipShortcutModeNotes = findViewById(R.id.chipShortcutModeNotes);
        chipShortcutModePass = findViewById(R.id.chipShortcutModePass);
        shortcutsAppsPane = findViewById(R.id.shortcutsAppsPane);
        shortcutsNotesPane = findViewById(R.id.shortcutsNotesPane);
        shortcutsBarcodePane = findViewById(R.id.shortcutsBarcodePane);
        editAppSearch = findViewById(R.id.editAppSearch);
        checklistItemsContainer = findViewById(R.id.checklistItemsContainer);
        editNewChecklistItem = findViewById(R.id.editNewChecklistItem);
        btnAddChecklistItem = findViewById(R.id.btnAddChecklistItem);
        islandBarcodeView = findViewById(R.id.islandBarcodeView);
        txtBarcodeLabel = findViewById(R.id.txtBarcodeLabel);
        btnEditBarcodePass = findViewById(R.id.btnEditBarcodePass);
        this.expandedTopClearancePx = CutoutHelper.dpToPx(context, 16);

        RecyclerView recyclerShortcuts = findViewById(R.id.recyclerIslandShortcuts);
        recyclerShortcuts.setLayoutManager(
                new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false));
        shortcutAdapter = new IslandShortcutAdapter(entry -> {
            if (callback != null) callback.onShortcutClicked(entry);
        });
        recyclerShortcuts.setAdapter(shortcutAdapter);

        wireInteractiveControls(recyclerShortcuts);
    }

    private GradientDrawable makeCircleBg() {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(Color.BLACK);
        return d;
    }

    private void wireInteractiveControls(RecyclerView recyclerShortcuts) {
        interactiveChildViews.addAll(Arrays.asList(
                secondaryPillLeft,
                secondaryPillRight,
                btnContextShortcuts,
                btnContextSettings,
                musicSeekBar,
                musicWavyBar,
                btnMusicPrev,
                btnMusicPlayPause,
                btnMusicNext,
                btnMusicOpenApp,
                btnCallAnswer,
                btnCallDecline,
                btnTimerCircleToggle,
                btnTimerCircleReset,
                timerLabelText,
                btnChargingAction,
                btnVolumeMuteToggle,
                chipVolMute,
                chipVolVibrate,
                chipVolOutput,
                txtVolumeRingerMode,
                btnVolumeExpandStreams,
                volumeSeekBar,
                seekStreamMedia,
                seekStreamRing,
                seekStreamNotif,
                seekStreamAlarm,
                btnGenericReply,
                btnGenericOpen,
                btnGenericDismiss,
                genericReplyBar,
                editIslandReply,
                btnSendIslandReply,
                chipShortcutModeApps,
                chipShortcutModeNotes,
                chipShortcutModePass,
                editAppSearch,
                checklistItemsContainer,
                editNewChecklistItem,
                btnAddChecklistItem,
                btnEditBarcodePass,
                recyclerShortcuts
        ));

        OnClickListener secondaryClick = v -> {
            if (callback != null && currentSecondaryMode != null) {
                callback.onSecondaryPillTapped(currentSecondaryMode);
            }
        };
        secondaryPillLeft.setOnClickListener(secondaryClick);
        secondaryPillRight.setOnClickListener(secondaryClick);

        btnContextShortcuts.setOnClickListener(v -> {
            if (callback != null) callback.onShowShortcutsPanel();
        });
        btnContextSettings.setOnClickListener(v -> {
            if (callback != null) callback.onOpenMainApp();
        });

        btnMusicPrev.setOnClickListener(v -> { if (callback != null) callback.onMusicPrev(); });
        btnMusicPlayPause.setOnClickListener(v -> { if (callback != null) callback.onMusicPlayPause(); });
        btnMusicNext.setOnClickListener(v -> { if (callback != null) callback.onMusicNext(); });
        btnMusicOpenApp.setOnClickListener(v -> { if (callback != null) callback.onMusicOpenApp(); });

        musicSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && boundMediaDurationMs > 0) {
                    long pos = Math.round((progress / 1000f) * boundMediaDurationMs);
                    updateMusicTimestamps(pos, boundMediaDurationMs);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) { userSeekingMusic = true; }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                userSeekingMusic = false;
                if (callback != null && boundMediaDurationMs > 0) {
                    long pos = Math.round((seekBar.getProgress() / 1000f) * boundMediaDurationMs);
                    callback.onMusicSeek(pos);
                }
            }
        });

        musicWavyBar.setInteractive(true, new WavyProgressView.OnSeekListener() {
            @Override
            public void onSeekStart() { userSeekingMusic = true; }

            @Override
            public void onSeekChanged(float fraction, boolean fromUser) {
                if (fromUser && boundMediaDurationMs > 0) {
                    long pos = Math.round(fraction * boundMediaDurationMs);
                    updateMusicTimestamps(pos, boundMediaDurationMs);
                }
            }

            @Override
            public void onSeekStop(float finalFraction) {
                userSeekingMusic = false;
                if (callback != null && boundMediaDurationMs > 0) {
                    callback.onMusicSeek(Math.round(finalFraction * boundMediaDurationMs));
                }
            }
        });

        btnChargingAction.setOnClickListener(v -> {
            if (callback != null) callback.onOpenMainApp();
        });

        btnCallAnswer.setOnClickListener(v -> {
            if (callback != null && boundCall != null) callback.onCallPrimaryAction(boundCall);
        });
        btnCallDecline.setOnClickListener(v -> {
            if (callback != null && boundCall != null) callback.onCallSecondaryAction(boundCall);
        });

        btnTimerCircleToggle.setOnClickListener(v -> {
            if (callback != null) callback.onTimerToggle(currentIsStopwatch);
        });
        btnTimerCircleReset.setOnClickListener(v -> {
            if (callback != null) callback.onTimerReset(currentIsStopwatch);
        });
        timerLabelText.setOnClickListener(v -> {
            if (callback != null && !currentIsStopwatch) callback.onCycleTimer();
        });

        // Volume controls
        btnVolumeMuteToggle.setOnClickListener(v -> {
            if (callback != null) callback.onVolumeMuteToggle(boundVolumeStream);
        });
        chipVolMute.setOnClickListener(v -> {
            if (callback != null) callback.onVolumeMuteToggle(boundVolumeStream);
        });
        chipVolVibrate.setOnClickListener(v -> {
            if (callback != null) callback.onVolumeVibrateToggle();
        });
        chipVolOutput.setOnClickListener(v -> {
            if (callback != null) callback.onVolumeOutputClicked();
        });
        txtVolumeRingerMode.setOnClickListener(v -> {
            if (callback != null) callback.onVolumeVibrateToggle();
        });
        btnVolumeExpandStreams.setOnClickListener(v -> {
            streamsDrawerOpen = !streamsDrawerOpen;
            volumeStreamsDrawer.setVisibility(streamsDrawerOpen ? VISIBLE : GONE);
            btnVolumeExpandStreams.setText(streamsDrawerOpen ? "⌃" : "⌄");
            if (callback != null) callback.onVolumeStreamsDrawerToggled(streamsDrawerOpen);
        });

        volumeSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    volumePercentText.setText(progress + "%");
                    if (callback != null) callback.onVolumeChangedFromSlider(boundVolumeStream, progress);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) { userSeekingVolume = true; }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) { userSeekingVolume = false; }
        });

        wireMiniStreamSeek(seekStreamMedia, AudioManager.STREAM_MUSIC, txtStreamMediaVal, "MEDIA");
        wireMiniStreamSeek(seekStreamRing, AudioManager.STREAM_RING, txtStreamRingVal, "RING");
        wireMiniStreamSeek(seekStreamNotif, AudioManager.STREAM_NOTIFICATION, txtStreamNotifVal, "NOTIF");
        wireMiniStreamSeek(seekStreamAlarm, AudioManager.STREAM_ALARM, txtStreamAlarmVal, "ALARM");

        btnGenericOpen.setOnClickListener(v -> {
            if (sysAlertIsFlashlight && callback != null) {
                callback.onToggleFlashlightClicked();
                return;
            }
            if (callback != null && boundNotif != null) {
                callback.onNotificationOpen(boundNotif);
            }
        });
        btnGenericDismiss.setOnClickListener(v -> {
            if (callback == null || boundNotif == null) return;
            if (boundNotif.markReadIntent != null) {
                callback.onNotificationMarkRead(boundNotif);
            } else {
                callback.onNotificationDismiss(boundNotif);
            }
        });
        btnGenericReply.setOnClickListener(v -> {
            if (genericReplyBar.getVisibility() == VISIBLE) {
                genericReplyBar.setVisibility(GONE);
                if (callback != null) callback.onRequestInputFocus(false);
            } else {
                genericReplyBar.setVisibility(VISIBLE);
                requestInputAndShowKeyboard(editIslandReply);
            }
        });
        btnSendIslandReply.setOnClickListener(v -> submitInlineReply());
        editIslandReply.setOnClickListener(v -> requestInputAndShowKeyboard(editIslandReply));
        editIslandReply.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                submitInlineReply();
                return true;
            }
            return false;
        });

        chipShortcutModeApps.setOnClickListener(v -> switchShortcutPane(0));
        chipShortcutModeNotes.setOnClickListener(v -> switchShortcutPane(1));
        chipShortcutModePass.setOnClickListener(v -> switchShortcutPane(2));

        editAppSearch.setOnClickListener(v -> requestInputAndShowKeyboard(editAppSearch));
        editAppSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (callback != null) {
                    callback.onSearchAppsQuery(s != null ? s.toString() : "");
                }
            }
        });

        editNewChecklistItem.setOnClickListener(v -> requestInputAndShowKeyboard(editNewChecklistItem));
        btnAddChecklistItem.setOnClickListener(v -> addChecklistItemFromInput());
        editNewChecklistItem.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_SEND) {
                addChecklistItemFromInput();
                return true;
            }
            return false;
        });
        btnEditBarcodePass.setOnClickListener(v -> {
            if (callback != null) callback.onOpenMainApp();
        });
    }

    private void submitInlineReply() {
        String msg = editIslandReply.getText() != null ? editIslandReply.getText().toString().trim() : "";
        if (TextUtils.isEmpty(msg) || callback == null || boundNotif == null) return;
        editIslandReply.setText("");
        genericReplyBar.setVisibility(GONE);
        hideKeyboardAndClearFocus();
        callback.onNotificationReply(boundNotif, msg);
    }

    private void requestInputAndShowKeyboard(EditText edit) {
        if (callback != null) {
            callback.onRequestInputFocus(true);
        }
        edit.setFocusableInTouchMode(true);
        edit.requestFocus();
        touchHandler.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 80L);
    }

    private void hideKeyboardAndClearFocus() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(getWindowToken(), 0);
        }
        editIslandReply.clearFocus();
        editAppSearch.clearFocus();
        editNewChecklistItem.clearFocus();
        if (callback != null) {
            callback.onRequestInputFocus(false);
        }
    }

    private void switchShortcutPane(int idx) {
        this.shortcutPaneIndex = idx;
        shortcutsAppsPane.setVisibility(idx == 0 ? VISIBLE : GONE);
        shortcutsNotesPane.setVisibility(idx == 1 ? VISIBLE : GONE);
        shortcutsBarcodePane.setVisibility(idx == 2 ? VISIBLE : GONE);
        styleShortcutChip(chipShortcutModeApps, idx == 0);
        styleShortcutChip(chipShortcutModeNotes, idx == 1);
        styleShortcutChip(chipShortcutModePass, idx == 2);
        if (idx != 0 && TextUtils.isEmpty(editNewChecklistItem.getText())) {
            hideKeyboardAndClearFocus();
        }
    }

    private void styleShortcutChip(TextView chip, boolean selected) {
        chip.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(selected ? "#F3C87B" : "#25222E")));
        chip.setTextColor(Color.parseColor(selected ? "#2A1D00" : "#D4CEDD"));
    }

    private void addChecklistItemFromInput() {
        String text = editNewChecklistItem.getText() != null ? editNewChecklistItem.getText().toString().trim() : "";
        if (TextUtils.isEmpty(text)) return;
        editNewChecklistItem.setText("");
        hideKeyboardAndClearFocus();
        String updated = TextUtils.isEmpty(lastChecklistRawRendered)
                ? ("0:" + text)
                : (lastChecklistRawRendered + "\n0:" + text);
        renderChecklistRows(updated);
        if (callback != null) {
            callback.onQuickChecklistChanged(updated);
        }
    }

    private void renderChecklistRows(String raw) {
        lastChecklistRawRendered = raw != null ? raw : "";
        checklistItemsContainer.removeAllViews();
        if (TextUtils.isEmpty(lastChecklistRawRendered)) return;
        String[] lines = lastChecklistRawRendered.split("\\r?\\n");
        List<String> normalized = new ArrayList<>();
        for (String line : lines) {
            if (!TextUtils.isEmpty(line.trim())) normalized.add(line.trim());
        }
        for (int i = 0; i < normalized.size(); i++) {
            final int rowIdx = i;
            String entry = normalized.get(i);
            boolean checked = entry.startsWith("1:");
            String label = entry.length() > 2 && (entry.startsWith("1:") || entry.startsWith("0:"))
                    ? entry.substring(2) : entry;

            CheckBox cb = new CheckBox(getContext());
            cb.setText(label);
            cb.setChecked(checked);
            cb.setTextColor(Color.parseColor(checked ? "#657B61" : "#182616"));
            cb.setButtonTintList(ColorStateList.valueOf(Color.parseColor("#3B6939")));
            cb.setTextSize(13f);
            if (checked) {
                cb.setPaintFlags(cb.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            cb.setOnCheckedChangeListener((b, isChecked) -> {
                normalized.set(rowIdx, (isChecked ? "1:" : "0:") + label);
                String nextRaw = TextUtils.join("\n", normalized);
                lastChecklistRawRendered = nextRaw;
                b.setTextColor(Color.parseColor(isChecked ? "#657B61" : "#182616"));
                b.setPaintFlags(isChecked
                        ? (b.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG)
                        : (b.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG));
                if (callback != null) {
                    callback.onQuickChecklistChanged(nextRaw);
                }
            });
            checklistItemsContainer.addView(cb);
        }
    }

    private void wireMiniStreamSeek(SeekBar bar, int streamType, TextView labelView, String prefix) {
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    labelView.setText(prefix + "  " + progress + "/" + seekBar.getMax());
                    if (callback != null) callback.onVolumeStreamIndexChanged(streamType, progress);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    public enum TouchGestureResult {
        TAP,
        SWIPE_LEFT,
        SWIPE_RIGHT,
        SWIPE_VERTICAL,
        IGNORED
    }

    /**
     * Pure gesture classifier for tap vs swipe detection with forgiving tap slop.
     */
    public static TouchGestureResult classifyTouchRelease(
            float dx,
            float dy,
            long durationMs,
            boolean movedBeyondTap,
            float swipeThresholdPx
    ) {
        if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > swipeThresholdPx) {
            return dx < 0 ? TouchGestureResult.SWIPE_LEFT : TouchGestureResult.SWIPE_RIGHT;
        }
        if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > swipeThresholdPx) {
            return TouchGestureResult.SWIPE_VERTICAL;
        }
        if (!movedBeyondTap && durationMs < 450L) {
            return TouchGestureResult.TAP;
        }
        return TouchGestureResult.IGNORED;
    }

    private boolean isTouchInsideAnyInteractiveView(MotionEvent ev) {
        float x = ev.getX();
        float y = ev.getY();
        for (View child : interactiveChildViews) {
            if (child == null || !child.isShown() || !child.isEnabled()) {
                continue;
            }
            child.getLocationInWindow(tmpLocation);
            int left = tmpLocation[0];
            int top = tmpLocation[1];
            int right = left + child.getWidth();
            int bottom = top + child.getHeight();
            if (x >= left && x <= right && y >= top && y <= bottom) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev == null) {
            return false;
        }
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_OUTSIDE) {
            if (expandLevel == ExpandLevel.EXPANDED && callback != null) {
                callback.onOutsideTapped();
            }
            return false;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            touchHandler.removeCallbacks(longPressRunnable);
            trackingInteractiveChild = isTouchInsideAnyInteractiveView(ev);
            if (trackingInteractiveChild) {
                return super.dispatchTouchEvent(ev);
            }
            downRawX = ev.getRawX();
            downRawY = ev.getRawY();
            downTimeMs = SystemClock.uptimeMillis();
            movedBeyondTap = false;
            longPressFired = false;
            touchHandler.postDelayed(longPressRunnable, 520L);
            super.dispatchTouchEvent(ev);
            return true;
        }

        if (trackingInteractiveChild) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                trackingInteractiveChild = false;
            }
            return super.dispatchTouchEvent(ev);
        }

        if (action == MotionEvent.ACTION_MOVE) {
            float dx = ev.getRawX() - downRawX;
            float dy = ev.getRawY() - downRawY;
            if (Math.abs(dx) > tapSlopPx || Math.abs(dy) > tapSlopPx) {
                movedBeyondTap = true;
                touchHandler.removeCallbacks(longPressRunnable);
            }
            super.dispatchTouchEvent(ev);
            return true;
        }

        if (action == MotionEvent.ACTION_UP) {
            touchHandler.removeCallbacks(longPressRunnable);
            super.dispatchTouchEvent(ev);
            if (longPressFired) {
                return true;
            }
            float dx = ev.getRawX() - downRawX;
            float dy = ev.getRawY() - downRawY;
            long duration = SystemClock.uptimeMillis() - downTimeMs;
            TouchGestureResult result = classifyTouchRelease(
                    dx, dy, duration, movedBeyondTap, swipeThresholdPx);
            if (callback == null) {
                return true;
            }
            switch (result) {
                case SWIPE_LEFT:
                    callback.onSwipeLeft();
                    break;
                case SWIPE_RIGHT:
                    callback.onSwipeRight();
                    break;
                case SWIPE_VERTICAL:
                    if (expandLevel == ExpandLevel.EXPANDED
                            && expandedScrollContainer != null
                            && ((dy < 0 && expandedScrollContainer.canScrollVertically(1))
                            || (dy > 0 && expandedScrollContainer.canScrollVertically(-1)))) {
                        // Allow vertical scrolling inside tall expanded panels without collapsing
                        break;
                    }
                    callback.onSwipeDown();
                    break;
                case TAP:
                    handleTapUp();
                    break;
                case IGNORED:
                default:
                    break;
            }
            return true;
        }

        if (action == MotionEvent.ACTION_CANCEL) {
            touchHandler.removeCallbacks(longPressRunnable);
            trackingInteractiveChild = false;
            movedBeyondTap = false;
            return super.dispatchTouchEvent(ev);
        }

        return super.dispatchTouchEvent(ev);
    }

    private void handleTapUp() {
        if (callback == null) {
            return;
        }
        // In expanded state or when double-tap is unassigned, respond immediately on single tap
        if (expandLevel == ExpandLevel.EXPANDED || !doubleTapActionEnabled) {
            touchHandler.removeCallbacks(pendingSingleTapRunnable);
            lastTapUpMs = 0L;
            callback.onIslandSingleTap();
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (now - lastTapUpMs < 240L) {
            touchHandler.removeCallbacks(pendingSingleTapRunnable);
            lastTapUpMs = 0L;
            callback.onIslandDoubleTap();
        } else {
            lastTapUpMs = now;
            touchHandler.removeCallbacks(pendingSingleTapRunnable);
            touchHandler.postDelayed(pendingSingleTapRunnable, 240L);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        touchHandler.removeCallbacksAndMessages(null);
        super.onDetachedFromWindow();
    }

    public ExpandLevel getExpandLevel() {
        return expandLevel;
    }

    public IslandMode getCurrentMode() {
        return currentMode;
    }

    public void setContextBarVisible(boolean visible) {
        this.contextBarVisible = visible;
    }

    public boolean isContextBarVisible() {
        return contextBarVisible;
    }

    public void updateShortcuts(List<AppEntry> shortcuts) {
        shortcutAdapter.submitList(shortcuts);
    }

    public void applyShapeAndTypography(DynaPrefs prefs) {
        animatorController.setMotionStyle(prefs.getMotionStyle());
        animatorController.setSpeedMultiplier(prefs.getAnimSpeedMultiplier());

        int bgAlpha = Math.round((prefs.getBgAlphaPct() / 100f) * 255f);
        int bgColor = Color.argb(bgAlpha, 0, 0, 0);
        pillBackground.setColor(bgColor);
        secondaryBgLeft.setColor(bgColor);
        secondaryBgRight.setColor(bgColor);

        int strokePx = Math.round((prefs.getStrokeWidthTenths() / 10f) * getResources().getDisplayMetrics().density);
        if (strokePx > 0 || prefs.isBevelEnabled()) {
            int baseColor = prefs.getStrokeColor();
            int alphaPct = prefs.isBevelEnabled() ? Math.max(20, prefs.getStrokeAlphaPct()) : prefs.getStrokeAlphaPct();
            int strokeAlpha = Math.round((alphaPct / 100f) * 255f);
            int finalStrokeColor = Color.argb(strokeAlpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor));
            int w = Math.max(1, strokePx);
            pillBackground.setStroke(w, finalStrokeColor);
            secondaryBgLeft.setStroke(1, finalStrokeColor);
            secondaryBgRight.setStroke(1, finalStrokeColor);
        } else {
            pillBackground.setStroke(0, Color.TRANSPARENT);
            secondaryBgLeft.setStroke(0, Color.TRANSPARENT);
            secondaryBgRight.setStroke(0, Color.TRANSPARENT);
        }

        // Typography scaling
        float scale = prefs.getTextSizePct() / 100f;
        Typeface tf = "mono".equals(prefs.getFontFamily())
                ? Typeface.MONOSPACE
                : ("serif".equals(prefs.getFontFamily()) ? Typeface.SERIF : Typeface.SANS_SERIF);
        int style = "bold".equals(prefs.getTextWeight()) ? Typeface.BOLD : Typeface.NORMAL;
        musicTitle.setTypeface(tf, style);
        musicTitle.setTextSize(15f * scale);
        callTitle.setTypeface(tf, style);
        callTitle.setTextSize(16f * scale);
        navInstructionText.setTypeface(tf, style);
        navInstructionText.setTextSize(15f * scale);
        genericTitle.setTypeface(tf, style);
        genericTitle.setTextSize(14f * scale);
    }

    public void applyPlacementSpacer(CutoutHelper.Placement placement) {
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) compactCutoutSpacer.getLayoutParams();
        if (placement.cutoutSpacerWidthPx > 0) {
            lp.width = placement.cutoutSpacerWidthPx;
            lp.weight = 1f;
            compactCutoutSpacer.setMinimumWidth(placement.cutoutSpacerWidthPx);
        } else {
            lp.width = 0;
            lp.weight = 1f;
            compactCutoutSpacer.setMinimumWidth(0);
        }
        compactCutoutSpacer.setLayoutParams(lp);
        this.expandedTopClearancePx = Math.max(CutoutHelper.dpToPx(getContext(), 16), placement.expandedTopCutoutClearancePx);
        if (expandedScrollInner != null) {
            int padH = CutoutHelper.dpToPx(getContext(), 18);
            int padB = CutoutHelper.dpToPx(getContext(), 16);
            expandedScrollInner.setPadding(padH, expandedTopClearancePx, padH, padB);
        }
        if (expandLevel == ExpandLevel.COMPACT) {
            currentRadiusPx = placement.cornerRadiusPx;
            pillBackground.setCornerRadius(currentRadiusPx);
        }
    }

    private static int buildOverlayFlags(boolean watchOutside) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) {
            flags |= WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        }
        if (watchOutside) {
            flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        }
        return flags;
    }

    public void syncWindowDimensions(
            boolean expand,
            WindowManager windowManager,
            WindowManager.LayoutParams params,
            CutoutHelper.Placement placement,
            IslandMode mode,
            boolean hasSecondaryBubble
    ) {
        syncWindowDimensions(expand, windowManager, params, placement, mode, hasSecondaryBubble, true);
    }

    public void syncWindowDimensions(
            boolean expand,
            WindowManager windowManager,
            WindowManager.LayoutParams params,
            CutoutHelper.Placement placement,
            IslandMode mode,
            boolean hasSecondaryBubble,
            boolean secondaryOnLeft
    ) {
        ExpandLevel targetLevel = expand ? ExpandLevel.EXPANDED : ExpandLevel.COMPACT;
        boolean levelChanged = (this.expandLevel != targetLevel);
        this.expandLevel = targetLevel;

        if (expand) {
            setAlpha(1f);
            outerWrapper.setPadding(0, 0, 0, 0);
            secondaryPillLeft.setVisibility(GONE);
            secondaryPillRight.setVisibility(GONE);
            int expandedW = placement.expandedWidthPx;
            int expandedH = Math.min(getExpandedHeightPx(mode), placement.maxExpandedHeightPx);
            int targetX = placement.xOffsetPx;
            int targetY = placement.expandedYOffsetPx;
            float targetRadius = CutoutHelper.dpToPx(getContext(), getExpandedCornerRadiusDp(mode));

            params.flags = buildOverlayFlags(true);

            if (levelChanged) {
                animatorController.crossFadeContent(compactContainer, expandedScrollContainer, true);
            }
            animatorController.animatePillMorph(
                    windowManager,
                    this,
                    rootPill,
                    params,
                    pillBackground,
                    expandedW,
                    expandedH,
                    targetX,
                    targetY,
                    expandedW,
                    expandedH,
                    currentRadiusPx,
                    targetRadius,
                    true,
                    true,
                    null
            );
            currentRadiusPx = targetRadius;
        } else {
            hideKeyboardAndClearFocus();
            genericReplyBar.setVisibility(GONE);
            contextBarVisible = false;
            outerWrapper.setPadding(0, 0, 0, placement.touchBottomPadPx);
            int baseW = (mode == IslandMode.IDLE || mode == IslandMode.SHORTCUTS)
                    ? placement.compactWidthPx
                    : placement.compactActiveWidthPx;
            int baseX = (mode == IslandMode.IDLE || mode == IslandMode.SHORTCUTS)
                    ? placement.xOffsetPx
                    : placement.compactActiveXOffsetPx;
            int extraSecondary = hasSecondaryBubble ? CutoutHelper.dpToPx(getContext(), 38) : 0;
            int compactW = baseW + extraSecondary;
            int targetX = extraSecondary == 0
                    ? baseX
                    : (secondaryOnLeft ? baseX - (extraSecondary / 2) : baseX + (extraSecondary / 2));
            int compactH = placement.compactHeightPx + placement.touchBottomPadPx;
            int targetY = placement.yOffsetPx;

            params.flags = buildOverlayFlags(false);

            if (mode == IslandMode.IDLE && hideWhenEmptyEnabled) {
                setAlpha(0.01f);
            } else {
                setAlpha(1f);
            }

            if (levelChanged) {
                // Keep secondary pill hidden while main pill shrinks, then pop/teardrop it cleanly in onEnd
                secondaryPillLeft.setVisibility(GONE);
                secondaryPillRight.setVisibility(GONE);
                animatorController.crossFadeContent(expandedScrollContainer, compactContainer, false);
            }
            final boolean showSecOnEnd = levelChanged && hasSecondaryBubble;
            animatorController.animatePillMorph(
                    windowManager,
                    this,
                    rootPill,
                    params,
                    pillBackground,
                    compactW,
                    compactH,
                    targetX,
                    targetY,
                    baseW,
                    placement.compactHeightPx,
                    currentRadiusPx,
                    placement.cornerRadiusPx,
                    false,
                    levelChanged || rootPill.getWidth() != baseW,
                    () -> {
                        if (showSecOnEnd && currentSecondaryMode != null) {
                            View sec = pendingSecondaryOnLeft ? secondaryPillLeft : secondaryPillRight;
                            sec.setVisibility(VISIBLE);
                            animatorController.animateSecondaryReveal(sec, pendingSecondarySeparation, pendingSecondaryOnLeft);
                        }
                    }
            );
            currentRadiusPx = placement.cornerRadiusPx;
        }
    }

    private int getExpandedCornerRadiusDp(IslandMode mode) {
        if (mode == IslandMode.TIMER
                || mode == IslandMode.STOPWATCH
                || mode == IslandMode.CHARGING
                || mode == IslandMode.CHARGING_COMPLETE
                || mode == IslandMode.LOW_BATTERY
                || mode == IslandMode.CALL) {
            return 34;
        }
        return 38;
    }

    public int getExpandedHeightPx(IslandMode mode) {
        int extraBar = contextBarVisible ? 30 : 0;
        int topCutoutExtraDp = Math.max(0, Math.round(
                (expandedTopClearancePx - CutoutHelper.dpToPx(getContext(), 16))
                        / getResources().getDisplayMetrics().density));
        int dp;
        switch (mode) {
            case MUSIC:
                dp = 170;
                break;
            case NAVIGATION:
                dp = 122;
                break;
            case TIMER:
            case STOPWATCH:
            case TIMER_DONE:
            case CHARGING:
            case CHARGING_COMPLETE:
            case LOW_BATTERY:
                dp = 86;
                break;
            case CALL:
                dp = 88;
                break;
            case VOLUME:
                dp = streamsDrawerOpen ? 296 : 146;
                break;
            case SHORTCUTS:
            case IDLE:
                dp = shortcutPaneIndex == 1 ? 210 : (shortcutPaneIndex == 2 ? 156 : 178);
                break;
            case NOTIFICATION:
            case LIVE_ACTIVITY:
            case CONNECTIVITY:
            case SYSTEM_ALERT:
            default:
                dp = (genericReplyBar != null && genericReplyBar.getVisibility() == VISIBLE) ? 186 : 138;
                break;
        }
        return CutoutHelper.dpToPx(getContext(), dp + extraBar + topCutoutExtraDp);
    }

    public void render(
            IslandData data,
            IslandMode mode,
            IslandMode secondaryMode,
            List<IslandMode> availableModes,
            DynaPrefs prefs,
            boolean screenOn
    ) {
        boolean modeChanged = (this.currentMode != mode);
        this.currentMode = mode;
        this.currentSecondaryMode = secondaryMode;
        this.sysAlertIsFlashlight = false;
        this.hideWhenEmptyEnabled = prefs.isHideWhenEmpty();
        this.doubleTapActionEnabled = prefs.getGestureAction(
                DynaPrefs.KEY_GESTURE_DOUBLE_TAP, GestureAction.NONE) != GestureAction.NONE;

        applyShapeAndTypography(prefs);

        // Hide when empty (keep 0.01f alpha in compact IDLE so gestures still respond!)
        if (mode == IslandMode.IDLE && expandLevel == ExpandLevel.COMPACT && prefs.isHideWhenEmpty()) {
            setAlpha(0.01f);
        } else {
            setAlpha(1f);
        }

        // Secondary circular bubble (only when compact + enabled + secondary activity exists)
        renderSecondaryPill(data, secondaryMode, prefs);

        resetCompactSlots();
        hideAllExpandedPanels();

        if (contextBarVisible) {
            expandedContextBar.setVisibility(VISIBLE);
            int idx = availableModes.indexOf(mode);
            if (availableModes.size() > 1 && idx >= 0) {
                txtActivityIndicator.setText(String.format(
                        Locale.US, "%d/%d • Swipe to switch", idx + 1, availableModes.size()));
            } else {
                txtActivityIndicator.setText("Quick Actions");
            }
        } else {
            expandedContextBar.setVisibility(GONE);
        }

        switch (mode) {
            case CALL:
                renderCall(data, screenOn);
                break;
            case MUSIC:
                renderMusic(data, prefs, screenOn);
                break;
            case NAVIGATION:
                renderNavigation(data);
                break;
            case TIMER:
            case STOPWATCH:
            case TIMER_DONE:
                renderTimer(data, mode, prefs);
                break;
            case CHARGING:
            case CHARGING_COMPLETE:
            case LOW_BATTERY:
                renderBattery(data, mode, prefs, screenOn);
                break;
            case VOLUME:
                renderVolume(data);
                break;
            case CONNECTIVITY:
                renderConnectivity(data);
                break;
            case SYSTEM_ALERT:
                renderSystemAlert(data);
                break;
            case LIVE_ACTIVITY:
                renderLiveActivity(data, prefs);
                break;
            case NOTIFICATION:
                renderNotification(data, prefs);
                break;
            case SHORTCUTS:
                renderShortcutsMode(prefs);
                break;
            case IDLE:
            default:
                renderIdle(data, prefs);
                break;
        }

        if (expandLevel == ExpandLevel.EXPANDED
                && mode == IslandMode.MUSIC
                && prefs.isMatchCoverColorEnabled()
                && data.mediaAlbumArt != null
                && !data.mediaAlbumArt.isRecycled()) {
            applyMusicAmbientTint(data.mediaAlbumArt, prefs.getBgAlphaPct());
        } else {
            int bgAlpha = Math.round((prefs.getBgAlphaPct() / 100f) * 255f);
            pillBackground.setColors(new int[]{Color.argb(bgAlpha, 0, 0, 0), Color.argb(bgAlpha, 0, 0, 0)});
        }

        if (modeChanged && expandLevel == ExpandLevel.EXPANDED) {
            animatorController.playSubtleSwitchTransition(expandedScrollContainer);
        }
    }

    private void applyMusicAmbientTint(Bitmap art, int bgAlphaPct) {
        int stepX = Math.max(1, art.getWidth() / 6);
        int stepY = Math.max(1, art.getHeight() / 6);
        long r = 0, g = 0, b = 0, count = 0;
        for (int x = 0; x < art.getWidth(); x += stepX) {
            for (int y = 0; y < art.getHeight(); y += stepY) {
                int p = art.getPixel(x, y);
                r += Color.red(p);
                g += Color.green(p);
                b += Color.blue(p);
                count++;
            }
        }
        if (count == 0) return;
        int alpha = Math.round((bgAlphaPct / 100f) * 255f);
        int avgR = (int) (r / count);
        int avgG = (int) (g / count);
        int avgB = (int) (b / count);
        // Subtle rich dark ambient glow fading cleanly to deep black at top camera area
        int topColor = Color.argb(alpha, Math.round(avgR * 0.14f), Math.round(avgG * 0.12f), Math.round(avgB * 0.12f));
        int botColor = Color.argb(alpha, Math.round(avgR * 0.36f), Math.round(avgG * 0.28f), Math.round(avgB * 0.24f));
        pillBackground.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        pillBackground.setColors(new int[]{topColor, botColor});
    }

    private void renderSecondaryPill(IslandData data, IslandMode secondaryMode, DynaPrefs prefs) {
        boolean wasLeftVisible = secondaryPillLeft.getVisibility() == VISIBLE;
        boolean wasRightVisible = secondaryPillRight.getVisibility() == VISIBLE;
        secondaryPillLeft.setVisibility(GONE);
        secondaryPillRight.setVisibility(GONE);
        secondaryLeftRing.setVisibility(GONE);
        secondaryRightRing.setVisibility(GONE);
        if (expandLevel == ExpandLevel.EXPANDED
                || !prefs.isSecondaryPillEnabled()
                || secondaryMode == null) {
            return;
        }
        boolean onLeft = "left".equals(prefs.getSecondarySide());
        pendingSecondaryOnLeft = onLeft;
        pendingSecondarySeparation = prefs.getSecondarySeparation();

        View container = onLeft ? secondaryPillLeft : secondaryPillRight;
        CircularRingView ring = onLeft ? secondaryLeftRing : secondaryRightRing;
        ImageView icon = onLeft ? secondaryLeftIcon : secondaryRightIcon;
        container.setVisibility(VISIBLE);
        icon.clearColorFilter();
        applySecondaryCircularClip(icon, secondaryMode == IslandMode.MUSIC && data.mediaAlbumArt != null && !data.mediaAlbumArt.isRecycled());

        int ringStyle = prefs.getProgressRingStyle();
        boolean showRing = prefs.isProgressRingEnabled();
        ring.setRingStyle(ringStyle);

        if (secondaryMode == IslandMode.MUSIC && data.mediaAlbumArt != null && !data.mediaAlbumArt.isRecycled()) {
            icon.setImageBitmap(data.mediaAlbumArt);
            if (showRing) {
                ring.setVisibility(VISIBLE);
                ring.setRingColor(Color.parseColor("#DABDFE"));
                float frac = data.mediaDurationMs > 0
                        ? (data.mediaPositionMs / (float) data.mediaDurationMs)
                        : 0.45f;
                ring.setIndeterminate(false);
                ring.setProgress(frac, true);
            }
        } else if (secondaryMode == IslandMode.MUSIC) {
            icon.setImageResource(R.drawable.ic_music_note);
            icon.setColorFilter(Color.WHITE);
            if (showRing) {
                ring.setVisibility(VISIBLE);
                ring.setRingColor(Color.parseColor("#DABDFE"));
                ring.setIndeterminate(data.isMediaPlaying);
            }
        } else if (secondaryMode == IslandMode.CALL) {
            icon.setImageResource(R.drawable.ic_call);
            icon.setColorFilter(Color.parseColor("#30D158"));
        } else if (secondaryMode == IslandMode.TIMER || secondaryMode == IslandMode.STOPWATCH) {
            icon.setImageResource(R.drawable.ic_timer);
            icon.setColorFilter(Color.parseColor("#FF9F0A"));
            if (showRing) {
                ring.setVisibility(VISIBLE);
                ring.setRingColor(Color.parseColor("#FF9F0A"));
                ring.setIndeterminate(false);
                if (secondaryMode == IslandMode.TIMER && data.timerRemainingMs > 0) {
                    trackedTimerMaxMs = Math.max(trackedTimerMaxMs, data.timerRemainingMs);
                    ring.setProgress(data.timerRemainingMs / (float) trackedTimerMaxMs, true);
                } else {
                    ring.setProgress(((data.stopwatchElapsedMs % 60_000L) / 60_000f), false);
                }
            }
        } else if (secondaryMode == IslandMode.CHARGING || secondaryMode == IslandMode.CHARGING_COMPLETE) {
            icon.setImageResource(R.drawable.ic_bolt);
            icon.setColorFilter(Color.parseColor("#30D158"));
            if (showRing) {
                ring.setVisibility(VISIBLE);
                ring.setRingColor(Color.parseColor("#30D158"));
                ring.setIndeterminate(false);
                ring.setProgress(data.batteryPercent / 100f, true);
            }
        } else if (secondaryMode == IslandMode.NAVIGATION) {
            icon.setImageResource(R.drawable.ic_nav_straight);
            icon.setColorFilter(Color.WHITE);
        } else {
            icon.setImageResource(R.drawable.ic_notifications);
            icon.setColorFilter(Color.WHITE);
        }

        boolean newlyShown = onLeft ? !wasLeftVisible : !wasRightVisible;
        if (newlyShown) {
            animatorController.animateSecondaryReveal(container, pendingSecondarySeparation, onLeft);
        }
    }

    public void updateMediaProgressOnly(long positionMs, long durationMs) {
        if (currentMode != IslandMode.MUSIC || userSeekingMusic) return;
        boundMediaDurationMs = durationMs;
        updateMusicTimestamps(positionMs, durationMs);
        if (durationMs > 0) {
            float fraction = Math.min(1f, Math.max(0f, positionMs / (float) durationMs));
            int p = Math.round(fraction * 1000f);
            musicSeekBar.setProgress(p);
            musicWavyBar.setProgress(fraction);
        }
    }

    private void applyCompactRoundedClip(boolean roundedBitmap) {
        if (!roundedBitmap) {
            compactLeftImage.setClipToOutline(false);
            compactLeftImage.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
            return;
        }
        final float radiusPx = CutoutHelper.dpToPx(getContext(), 5);
        compactLeftImage.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        compactLeftImage.setClipToOutline(true);
    }

    private void applySecondaryCircularClip(ImageView icon, boolean ovalClip) {
        if (!ovalClip) {
            icon.setClipToOutline(false);
            icon.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
            return;
        }
        icon.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        icon.setClipToOutline(true);
    }

    private void resetCompactSlots() {
        compactLeftWrapper.setVisibility(GONE);
        compactProgressRing.setVisibility(GONE);
        compactLeftImage.setVisibility(GONE);
        compactLeftImage.clearColorFilter();
        applyCompactRoundedClip(false);
        compactLeftText.setVisibility(GONE);
        compactRightText.setVisibility(GONE);
        compactRightText.setMaxWidth(CutoutHelper.dpToPx(getContext(), 44));
        compactRightIcon.setVisibility(GONE);
        compactRightIcon.clearColorFilter();
        compactWaveformContainer.setVisibility(GONE);
        animatorController.stopPulseAnimation(compactLeftImage);
    }

    private void hideAllExpandedPanels() {
        panelMusic.setVisibility(GONE);
        musicWavyBar.setWaving(false);
        panelCall.setVisibility(GONE);
        panelNavigation.setVisibility(GONE);
        panelTimer.setVisibility(GONE);
        panelCharging.setVisibility(GONE);
        panelVolume.setVisibility(GONE);
        panelGenericInfo.setVisibility(GONE);
        genericAppMiniBadge.setVisibility(GONE);
        genericTimeLabel.setVisibility(GONE);
        genericRightBadge.setVisibility(GONE);
        panelShortcuts.setVisibility(GONE);
        genericLiveProgress.setVisibility(GONE);
        genericWavyProgress.setVisibility(GONE);
        genericWavyProgress.setWaving(false);
        genericActionRow.setVisibility(GONE);
        btnGenericReply.setVisibility(GONE);
        btnGenericDismiss.setText(R.string.island_dismiss);
    }

    private void syncShortcutsSubViews(DynaPrefs prefs) {
        String checklistRaw = prefs.getQuickChecklistRaw();
        if (!TextUtils.equals(lastChecklistRawRendered, checklistRaw)) {
            renderChecklistRows(checklistRaw);
        }
        txtBarcodeLabel.setText(prefs.getBarcodeLabel());
        islandBarcodeView.setCodeValue(prefs.getBarcodeValue());
        switchShortcutPane(shortcutPaneIndex);
    }

    private void renderIdle(IslandData data, DynaPrefs prefs) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        if (prefs.isShortcutsEnabled() && (shortcutAdapter.getItemCount() > 0 || shortcutPaneIndex > 0)) {
            panelShortcuts.setVisibility(VISIBLE);
            syncShortcutsSubViews(prefs);
        } else {
            panelCharging.setVisibility(VISIBLE);
            chargingRingView.setRingStyle(prefs.getProgressRingStyle());
            chargingRingView.setRingColor(ContextCompat.getColor(getContext(), R.color.dyna_emerald));
            chargingRingView.setIndeterminate(false);
            chargingRingView.setProgress(data.batteryPercent / 100f, false);
            chargingSessionTime.setText("Battery");
            chargingPercentText.setText(data.batteryPercent + "%");
            chargingPercentText.setTextColor(Color.WHITE);
            chargingVoltageText.setText(data.batteryVoltageVolts > 0f
                    ? String.format(Locale.US, "%.1f V", data.batteryVoltageVolts) : "-- V");
            chargingTempText.setText(data.batteryTempCelsius > 0f
                    ? String.format(Locale.US, "%.1f°C", data.batteryTempCelsius) : "--°C");
            chargingAmpsText.setText(Math.abs(data.batteryCurrentAmps) > 0.01f
                    ? String.format(Locale.US, "≈ %.2f A", Math.abs(data.batteryCurrentAmps)) : "-- A");
            chargingWattsText.setText(Math.abs(data.batteryWatts) > 0.05f
                    ? String.format(Locale.US, "%.1f W", Math.abs(data.batteryWatts)) : "-- W");
            chargingStatusLabel.setText("DynaPulse");
            chargingDetailLabel.setText("Battery " + data.batteryPercent + "% • Tap outside to close");
            chargingIcon.setImageResource(R.drawable.ic_battery_full);
            chargingIcon.setColorFilter(ContextCompat.getColor(getContext(), R.color.dyna_emerald));
        }
    }

    private void renderShortcutsMode(DynaPrefs prefs) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        panelShortcuts.setVisibility(VISIBLE);
        syncShortcutsSubViews(prefs);
    }

    private void renderCall(IslandData data, boolean screenOn) {
        IslandNotificationData call = data.activeCall;
        boundCall = call;
        if (call == null) return;
        int green = Color.parseColor("#30D158");
        long elapsedMs = Math.max(0L, System.currentTimeMillis() - call.callStartWhenMs);
        String durText = call.isIncomingCall ? "Incoming" : TimerStopwatchManager.formatDuration(elapsedMs);

        compactLeftWrapper.setVisibility(VISIBLE);
        compactLeftImage.setVisibility(VISIBLE);
        compactLeftImage.setImageResource(R.drawable.ic_call);
        compactLeftImage.setColorFilter(green);
        compactLeftText.setVisibility(VISIBLE);
        compactLeftText.setText(durText);
        compactLeftText.setTextColor(green);

        compactWaveformContainer.setVisibility(VISIBLE);
        if (screenOn) {
            animatorController.startWaveformAnimation(compactWaveformBars);
        } else {
            animatorController.stopWaveformAnimation(compactWaveformBars);
        }

        panelCall.setVisibility(VISIBLE);
        if (call.largeIcon != null && !call.largeIcon.isRecycled()) {
            callAvatar.setImageBitmap(call.largeIcon);
            callAvatar.setPadding(0, 0, 0, 0);
            callAvatar.clearColorFilter();
        } else {
            callAvatar.setImageResource(R.drawable.ic_call);
            callAvatar.setColorFilter(green);
            int pad = CutoutHelper.dpToPx(getContext(), 10);
            callAvatar.setPadding(pad, pad, pad, pad);
        }
        callSubtitle.setText(call.appName + " • " + durText);
        callTitle.setText(call.title);
        btnCallDecline.setVisibility(call.secondaryActionIntent != null || call.contentIntent != null ? VISIBLE : GONE);
        btnCallAnswer.setVisibility(VISIBLE);
    }

    private void renderMusic(IslandData data, DynaPrefs prefs, boolean screenOn) {
        compactLeftWrapper.setVisibility(VISIBLE);
        compactLeftImage.setVisibility(VISIBLE);
        if (data.mediaAlbumArt != null && !data.mediaAlbumArt.isRecycled()) {
            applyCompactRoundedClip(true);
            compactLeftImage.setImageBitmap(data.mediaAlbumArt);
            musicAlbumArt.setImageBitmap(data.mediaAlbumArt);
            musicAlbumArt.setPadding(0, 0, 0, 0);
        } else {
            applyCompactRoundedClip(false);
            compactLeftImage.setImageResource(R.drawable.ic_music_note);
            compactLeftImage.setColorFilter(Color.WHITE);
            musicAlbumArt.setImageResource(R.drawable.ic_music_note);
            musicAlbumArt.setColorFilter(Color.WHITE);
            int p = CutoutHelper.dpToPx(getContext(), 12);
            musicAlbumArt.setPadding(p, p, p, p);
        }

        if (prefs.isMusicWaveformEnabled()) {
            compactWaveformContainer.setVisibility(VISIBLE);
            if (data.isMediaPlaying && screenOn) {
                animatorController.startWaveformAnimation(compactWaveformBars);
            } else {
                animatorController.stopWaveformAnimation(compactWaveformBars);
            }
        } else {
            animatorController.stopWaveformAnimation(compactWaveformBars);
        }

        panelMusic.setVisibility(VISIBLE);
        if (!TextUtils.equals(lastMediaTitle, data.mediaTitle)) {
            lastMediaTitle = data.mediaTitle;
            if (expandLevel == ExpandLevel.EXPANDED) {
                animatorController.playSubtleSwitchTransition(panelMusic);
            }
        }
        musicTitle.setText(!TextUtils.isEmpty(data.mediaTitle) ? data.mediaTitle : "Music");
        musicArtist.setText(!TextUtils.isEmpty(data.mediaArtist) ? data.mediaArtist : "Media Session");
        boundMediaDurationMs = data.mediaDurationMs;

        if (!userSeekingMusic) {
            updateMusicTimestamps(data.mediaPositionMs, data.mediaDurationMs);
            if (data.mediaDurationMs > 0) {
                float fraction = Math.min(1f, Math.max(0f, data.mediaPositionMs / (float) data.mediaDurationMs));
                int p = Math.round(fraction * 1000f);
                musicSeekBar.setProgress(p);
                musicSeekBar.setEnabled(data.canSeek);
                musicWavyBar.setProgress(fraction);
                musicWavyBar.setInteractive(data.canSeek, new WavyProgressView.OnSeekListener() {
                    @Override public void onSeekStart() { userSeekingMusic = true; }
                    @Override public void onSeekChanged(float f, boolean fromUser) {
                        if (fromUser && boundMediaDurationMs > 0) {
                            updateMusicTimestamps(Math.round(f * boundMediaDurationMs), boundMediaDurationMs);
                        }
                    }
                    @Override public void onSeekStop(float finalFraction) {
                        userSeekingMusic = false;
                        if (callback != null && boundMediaDurationMs > 0) {
                            callback.onMusicSeek(Math.round(finalFraction * boundMediaDurationMs));
                        }
                    }
                });
            } else {
                musicSeekBar.setProgress(0);
                musicSeekBar.setEnabled(false);
                musicWavyBar.setProgress(0f);
                musicWavyBar.setInteractive(false, null);
            }
        }
        musicWavyBar.setWaving(data.isMediaPlaying && screenOn);
        boolean warmArt = prefs.isMatchCoverColorEnabled()
                && data.mediaAlbumArt != null
                && !data.mediaAlbumArt.isRecycled();
        musicWavyBar.setActiveColor(Color.parseColor(warmArt ? "#FF8442" : "#F3C87B"));
        musicWavyBar.setTrackColor(Color.parseColor(warmArt ? "#5C3D31" : "#383340"));

        btnMusicPlayPause.setImageResource(data.isMediaPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
        btnMusicPrev.setEnabled(data.canSkipPrev);
        btnMusicPrev.setAlpha(data.canSkipPrev ? 1f : 0.35f);
        btnMusicNext.setEnabled(data.canSkipNext);
        btnMusicNext.setAlpha(data.canSkipNext ? 1f : 0.35f);

        for (View bar : expandedWaveformBars) {
            bar.setAlpha(data.isMediaPlaying ? 1f : 0.4f);
        }
    }

    private void updateMusicTimestamps(long positionMs, long durationMs) {
        musicElapsed.setText(TimerStopwatchManager.formatDuration(positionMs));
        if (durationMs > 0) {
            long rem = Math.max(0L, durationMs - positionMs);
            musicRemaining.setText("-" + TimerStopwatchManager.formatDuration(rem));
        } else {
            musicRemaining.setText("--:--");
        }
    }

    private void renderNavigation(IslandData data) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        IslandNotificationData nav = data.activeNavigation;
        if (nav == null) return;

        compactLeftWrapper.setVisibility(VISIBLE);
        compactLeftImage.setVisibility(VISIBLE);
        if (nav.appIcon != null && !nav.appIcon.isRecycled()) {
            compactLeftImage.setImageBitmap(nav.appIcon);
        } else {
            compactLeftImage.setImageResource(R.drawable.ic_nav_straight);
            compactLeftImage.setColorFilter(Color.WHITE);
        }
        String eta = !TextUtils.isEmpty(nav.navEta) ? nav.navEta : nav.navDistance;
        if (!TextUtils.isEmpty(eta)) {
            compactRightText.setVisibility(VISIBLE);
            compactRightText.setText(eta);
            compactRightText.setTextColor(Color.WHITE);
        }

        panelNavigation.setVisibility(VISIBLE);
        int arrowRes = R.drawable.ic_nav_straight;
        if (nav.navDirection == IslandNotificationData.NavDirection.LEFT) {
            arrowRes = R.drawable.ic_nav_left;
        } else if (nav.navDirection == IslandNotificationData.NavDirection.RIGHT) {
            arrowRes = R.drawable.ic_nav_right;
        } else if (nav.navDirection == IslandNotificationData.NavDirection.UTURN) {
            arrowRes = R.drawable.ic_nav_uturn;
        }
        navArrowIcon.setImageResource(arrowRes);
        navDistanceText.setText(!TextUtils.isEmpty(nav.navDistance) ? "In " + nav.navDistance : nav.appName);
        navInstructionText.setText(!TextUtils.isEmpty(nav.title) ? nav.title : nav.text);
        if (nav.appIcon != null && !nav.appIcon.isRecycled()) {
            navAppIcon.setImageBitmap(nav.appIcon);
        } else {
            navAppIcon.setImageResource(R.drawable.ic_nav_straight);
        }
        navEtaText.setText(!TextUtils.isEmpty(nav.navEta) ? nav.navEta : nav.text);
    }

    private void renderTimer(IslandData data, IslandMode mode, DynaPrefs prefs) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        boolean done = (mode == IslandMode.TIMER_DONE);
        boolean isStopwatch = (mode == IslandMode.STOPWATCH);
        this.currentIsStopwatch = isStopwatch;

        int amber = Color.parseColor(done ? "#FF453A" : "#FF9F0A");
        String formatted = done
                ? "0:00"
                : TimerStopwatchManager.formatDuration(isStopwatch ? data.stopwatchElapsedMs : data.timerRemainingMs);

        compactLeftWrapper.setVisibility(VISIBLE);
        if (prefs.isProgressRingEnabled() && !done) {
            compactProgressRing.setVisibility(VISIBLE);
            compactProgressRing.setRingStyle(prefs.getProgressRingStyle());
            compactProgressRing.setRingColor(amber);
            if (!isStopwatch && data.timerRemainingMs > 0) {
                trackedTimerMaxMs = Math.max(trackedTimerMaxMs, data.timerRemainingMs);
                compactProgressRing.setIndeterminate(false);
                compactProgressRing.setProgress(data.timerRemainingMs / (float) trackedTimerMaxMs, true);
            } else {
                compactProgressRing.setIndeterminate(false);
                compactProgressRing.setProgress((data.stopwatchElapsedMs % 60_000L) / 60_000f, false);
            }
        } else {
            trackedTimerMaxMs = 60_000L;
        }
        compactLeftImage.setVisibility(VISIBLE);
        compactLeftImage.setImageResource(isStopwatch ? R.drawable.ic_stopwatch : R.drawable.ic_timer);
        compactLeftImage.setColorFilter(amber);

        compactRightText.setVisibility(VISIBLE);
        compactRightText.setText(formatted);
        compactRightText.setTextColor(amber);

        panelTimer.setVisibility(VISIBLE);
        boolean running = isStopwatch ? data.stopwatchRunning : data.timerRunning;
        btnTimerCircleToggle.setVisibility(done ? GONE : VISIBLE);
        btnTimerCircleToggle.setImageResource(running ? R.drawable.ic_pause : R.drawable.ic_play);
        timerLabelText.setText(done ? "Time's Up" : (isStopwatch ? "Stopwatch" : data.focusedTimerLabel));
        timerLabelText.setTextColor(amber);
        timerCountdownText.setText(formatted);
        timerCountdownText.setTextColor(amber);
    }

    private void renderBattery(IslandData data, IslandMode mode, DynaPrefs prefs, boolean screenOn) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        boolean isLow = (mode == IslandMode.LOW_BATTERY);
        boolean isComplete = (mode == IslandMode.CHARGING_COMPLETE);
        boolean stopped = data.transientChargingStoppedActive && !data.isCharging;
        int color = isLow ? Color.parseColor("#FF453A")
                : (stopped ? Color.parseColor("#AEAEB2")
                : (isComplete ? Color.parseColor("#30D158") : Color.parseColor("#F3C87B")));

        compactLeftWrapper.setVisibility(VISIBLE);
        compactLeftImage.setVisibility(VISIBLE);
        compactLeftImage.setImageResource(isComplete || isLow || stopped ? R.drawable.ic_battery_full : R.drawable.ic_bolt);
        compactLeftImage.setColorFilter(color);
        if (screenOn && !isComplete && !isLow && !stopped) {
            animatorController.startPulseAnimation(compactLeftImage);
        }

        compactLeftText.setVisibility(VISIBLE);
        compactLeftText.setText(isLow ? "Low Battery" : (stopped ? "Unplugged" : (isComplete ? "Charged" : "Charging")));
        compactLeftText.setTextColor(Color.WHITE);

        compactRightText.setVisibility(VISIBLE);
        compactRightText.setText(data.batteryPercent + "%");
        compactRightText.setTextColor(color);

        panelCharging.setVisibility(VISIBLE);
        chargingRingView.setRingStyle(prefs.getProgressRingStyle());
        chargingRingView.setRingColor(color);
        chargingRingView.setIndeterminate(false);
        chargingRingView.setProgress(data.batteryPercent / 100f, true);

        if (data.isCharging && data.chargingSessionStartMs > 0L) {
            long elapsedMs = Math.max(0L, System.currentTimeMillis() - data.chargingSessionStartMs);
            chargingSessionTime.setText(TimerStopwatchManager.formatDuration(elapsedMs));
        } else {
            chargingSessionTime.setText(isLow ? "Low" : (stopped ? "Stopped" : (isComplete ? "Full" : "00:00")));
        }

        chargingPercentText.setText(data.batteryPercent + "%");
        chargingPercentText.setTextColor(Color.WHITE);
        chargingVoltageText.setText(data.batteryVoltageVolts > 0f
                ? String.format(Locale.US, "%.1f V", data.batteryVoltageVolts) : "-- V");
        chargingTempText.setText(data.batteryTempCelsius > 0f
                ? String.format(Locale.US, "%.1f°C", data.batteryTempCelsius) : "--°C");
        chargingAmpsText.setText(Math.abs(data.batteryCurrentAmps) > 0.01f
                ? String.format(Locale.US, "≈ %.2f A", Math.abs(data.batteryCurrentAmps)) : "-- A");
        chargingWattsText.setText(Math.abs(data.batteryWatts) > 0.05f
                ? String.format(Locale.US, "%.1f W", Math.abs(data.batteryWatts)) : "-- W");

        chargingStatusLabel.setText(isLow
                ? "Low Battery"
                : (stopped ? "Charging Stopped" : (isComplete ? "Fully Charged" : "Charging")));
        String detail = isLow
                ? "Connect charger soon"
                : (stopped ? "Power cable disconnected"
                : data.chargingSourceLabel + (data.batteryTempCelsius > 0f
                ? String.format(Locale.US, " • %.1f°C", data.batteryTempCelsius)
                : ""));
        chargingDetailLabel.setText(detail);
        chargingIcon.setImageResource(isComplete || isLow || stopped ? R.drawable.ic_battery_full : R.drawable.ic_bolt);
        chargingIcon.setColorFilter(color);
    }

    private void renderVolume(IslandData data) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        this.boundVolumeStream = data.volumeStreamType;
        int iconRes = data.volumeMuted ? R.drawable.ic_volume_off : R.drawable.ic_volume_up;
        int tint = data.volumeMuted ? Color.parseColor("#FF453A") : Color.WHITE;

        compactLeftWrapper.setVisibility(VISIBLE);
        compactLeftImage.setVisibility(VISIBLE);
        compactLeftImage.setImageResource(iconRes);
        compactLeftImage.setColorFilter(tint);
        compactRightText.setVisibility(VISIBLE);
        compactRightText.setText(data.volumeMuted ? "Muted" : data.volumePercent + "%");
        compactRightText.setTextColor(tint);

        panelVolume.setVisibility(VISIBLE);
        btnVolumeMuteToggle.setImageResource(iconRes);
        btnVolumeMuteToggle.setColorFilter(tint);
        volumeStreamLabel.setText(VolumeBroadcastReceiver.getStreamLabel(data.volumeStreamType));
        volumeOutputDevice.setText(data.audioOutputName);
        if (!userSeekingVolume) {
            volumeSeekBar.setProgress(data.volumePercent);
            volumePercentText.setText(data.volumePercent + "%");
        }
        chipVolMute.setText(data.volumeMuted ? "Unmute" : "Mute");
        chipVolVibrate.setText(data.ringerMode == AudioManager.RINGER_MODE_VIBRATE ? "Normal" : "Vibrate");

        // Sync multi-stream drawer values
        streamsDrawerOpen = data.volumeStreamsDrawerOpen;
        volumeStreamsDrawer.setVisibility(streamsDrawerOpen ? VISIBLE : GONE);
        btnVolumeExpandStreams.setText(streamsDrawerOpen ? "⌃" : "⌄");
        if (streamsDrawerOpen) {
            syncMiniStream(seekStreamMedia, txtStreamMediaVal, AudioManager.STREAM_MUSIC, "MEDIA");
            syncMiniStream(seekStreamRing, txtStreamRingVal, AudioManager.STREAM_RING, "RING");
            syncMiniStream(seekStreamNotif, txtStreamNotifVal, AudioManager.STREAM_NOTIFICATION, "NOTIF");
            syncMiniStream(seekStreamAlarm, txtStreamAlarmVal, AudioManager.STREAM_ALARM, "ALARM");
            txtVolumeRingerMode.setText("MODE: " + VolumeBroadcastReceiver.getRingerModeShortLabel(data.ringerMode));
        }
    }

    private void syncMiniStream(SeekBar bar, TextView label, int streamType, String prefix) {
        int cur = VolumeBroadcastReceiver.getStreamVolume(getContext(), streamType);
        int max = VolumeBroadcastReceiver.getStreamMaxVolume(getContext(), streamType);
        bar.setMax(max);
        bar.setProgress(cur);
        label.setText(prefix + "  " + cur + "/" + max);
    }

    private void renderConnectivity(IslandData data) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        int iconRes = data.connectivityIsBluetooth ? R.drawable.ic_bluetooth : R.drawable.ic_wifi;
        int tint = Color.parseColor("#64D2FF");

        compactLeftWrapper.setVisibility(VISIBLE);
        compactLeftImage.setVisibility(VISIBLE);
        compactLeftImage.setImageResource(iconRes);
        compactLeftImage.setColorFilter(tint);
        compactRightText.setVisibility(VISIBLE);
        compactRightText.setText(data.connectivityBadge);
        compactRightText.setTextColor(Color.WHITE);

        panelGenericInfo.setVisibility(VISIBLE);
        genericLeftIcon.setImageResource(iconRes);
        genericLeftIcon.setColorFilter(tint);
        genericSubLabel.setText(data.connectivityBadge);
        genericTitle.setText(data.connectivityTitle);
        genericBody.setText(data.connectivityDetail);
    }

    private void renderSystemAlert(IslandData data) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        int tint = Color.parseColor(data.systemAlertStateOn ? "#FF9F0A" : "#AEAEB2");
        int iconRes = R.drawable.ic_bolt;
        if (data.systemAlertType == AlertType.AIRPLANE_MODE || data.systemAlertType == AlertType.ROTATION) {
            iconRes = R.drawable.ic_nav_straight;
        } else if (data.systemAlertType == AlertType.DND) {
            iconRes = R.drawable.ic_volume_off;
        } else if (data.systemAlertType == AlertType.APP_CHANGE) {
            iconRes = R.drawable.ic_apps;
        }
        sysAlertIsFlashlight = (data.systemAlertType == AlertType.FLASHLIGHT);

        compactLeftWrapper.setVisibility(VISIBLE);
        compactLeftImage.setVisibility(VISIBLE);
        compactLeftImage.setImageResource(iconRes);
        compactLeftImage.setColorFilter(tint);

        compactRightText.setVisibility(VISIBLE);
        compactRightText.setText(data.systemAlertBadge);
        compactRightText.setTextColor(Color.WHITE);

        panelGenericInfo.setVisibility(VISIBLE);
        genericLeftIcon.setImageResource(iconRes);
        genericLeftIcon.setColorFilter(tint);
        genericSubLabel.setText(data.systemAlertBadge);
        genericTitle.setText(data.systemAlertTitle);
        genericBody.setText(data.systemAlertDetail);
        if (sysAlertIsFlashlight) {
            genericActionRow.setVisibility(VISIBLE);
            btnGenericDismiss.setVisibility(GONE);
            btnGenericOpen.setVisibility(VISIBLE);
            btnGenericOpen.setText(data.systemAlertStateOn ? "Turn Off" : "Turn On");
        }
    }

    private void renderLiveActivity(IslandData data, DynaPrefs prefs) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        IslandNotificationData live = data.activeLiveActivity;
        boundNotif = live;
        if (live == null) return;

        compactLeftWrapper.setVisibility(VISIBLE);
        if (prefs.isProgressRingEnabled() && (live.progressMax > 0 || live.progressIndeterminate)) {
            compactProgressRing.setVisibility(VISIBLE);
            compactProgressRing.setRingStyle(prefs.getProgressRingStyle());
            compactProgressRing.setRingColor(Color.parseColor("#B59CFF"));
            compactProgressRing.setIndeterminate(live.progressIndeterminate);
            if (live.progressMax > 0) {
                compactProgressRing.setProgress(live.progress / (float) live.progressMax, true);
            }
        }
        compactLeftImage.setVisibility(VISIBLE);
        if (live.appIcon != null && !live.appIcon.isRecycled()) {
            applyCompactRoundedClip(true);
            compactLeftImage.setImageBitmap(live.appIcon);
        } else {
            applyCompactRoundedClip(false);
            compactLeftImage.setImageResource(R.drawable.ic_notifications);
        }
        String rightLabel = live.progressMax > 0
                ? Math.round((live.progress * 100f) / live.progressMax) + "%"
                : live.liveBadge;
        compactRightText.setVisibility(VISIBLE);
        compactRightText.setText(rightLabel);
        compactRightText.setTextColor(Color.WHITE);

        panelGenericInfo.setVisibility(VISIBLE);
        if (live.appIcon != null && !live.appIcon.isRecycled()) {
            genericLeftIcon.setImageBitmap(live.appIcon);
            genericLeftIcon.setPadding(0, 0, 0, 0);
            genericLeftIcon.clearColorFilter();
        } else {
            genericLeftIcon.setImageResource(R.drawable.ic_notifications);
        }
        genericSubLabel.setText(live.appName + " • " + live.liveBadge);
        genericTitle.setText(live.title);
        genericBody.setText(live.text);
        if (live.progressMax > 0 || live.progressIndeterminate) {
            genericWavyProgress.setVisibility(VISIBLE);
            genericWavyProgress.setActiveColor(Color.parseColor("#A9CBA4"));
            genericWavyProgress.setTrackColor(Color.parseColor("#3D3744"));
            genericWavyProgress.setInteractive(false, null);
            float frac = live.progressMax > 0
                    ? Math.max(0f, Math.min(1f, live.progress / (float) live.progressMax))
                    : 0.45f;
            genericWavyProgress.setProgress(frac);
            genericWavyProgress.setWaving(true);

            genericRightBadge.setVisibility(VISIBLE);
            genericRightRing.setRingStyle(prefs.getProgressRingStyle());
            genericRightRing.setRingColor(Color.parseColor("#A9CBA4"));
            genericRightRing.setIndeterminate(live.progressIndeterminate && live.progressMax <= 0);
            if (live.progressMax > 0) {
                genericRightRing.setProgress(frac, true);
            }
            genericRightBadge.setOnClickListener(v -> {
                if (callback != null && boundNotif != null && boundNotif.contentIntent != null) {
                    callback.onNotificationOpen(boundNotif);
                }
            });
        }
        genericActionRow.setVisibility(GONE);
    }

    private void renderNotification(IslandData data, DynaPrefs prefs) {
        animatorController.stopWaveformAnimation(compactWaveformBars);
        IslandNotificationData notif = data.getCurrentNotification();
        String prevKey = boundNotif != null ? boundNotif.key : null;
        boundNotif = notif;
        if (notif == null) return;
        if (!TextUtils.equals(prevKey, notif.key)) {
            genericReplyBar.setVisibility(GONE);
        }

        compactLeftWrapper.setVisibility(VISIBLE);
        compactLeftImage.setVisibility(VISIBLE);
        boolean hasLargeAvatar = notif.largeIcon != null && !notif.largeIcon.isRecycled();
        boolean hasAppIcon = notif.appIcon != null && !notif.appIcon.isRecycled();
        if (hasAppIcon) {
            applyCompactRoundedClip(true);
            compactLeftImage.setImageBitmap(notif.appIcon);
        } else {
            compactLeftImage.setImageResource(R.drawable.ic_notifications);
            compactLeftImage.setColorFilter(Color.WHITE);
        }

        if (hasLargeAvatar) {
            genericLeftIcon.setImageBitmap(notif.largeIcon);
            genericLeftIcon.setPadding(0, 0, 0, 0);
            genericLeftIcon.clearColorFilter();
            if (hasAppIcon) {
                genericAppMiniBadge.setVisibility(VISIBLE);
                genericAppMiniBadge.setImageBitmap(notif.appIcon);
                genericAppMiniBadge.clearColorFilter();
            }
        } else if (hasAppIcon) {
            genericLeftIcon.setImageBitmap(notif.appIcon);
            genericLeftIcon.setPadding(0, 0, 0, 0);
            genericLeftIcon.clearColorFilter();
        } else {
            genericLeftIcon.setImageResource(R.drawable.ic_notifications);
            genericLeftIcon.setColorFilter(Color.WHITE);
        }

        compactRightText.setVisibility(VISIBLE);
        compactRightText.setText(notif.appName);
        compactRightText.setMaxWidth(CutoutHelper.dpToPx(getContext(), 34));
        compactRightText.setEllipsize(TextUtils.TruncateAt.END);
        compactRightText.setTextColor(Color.WHITE);

        panelGenericInfo.setVisibility(VISIBLE);
        String countSuffix = data.notificationQueue.size() > 1
                ? " (" + (data.notificationIndex + 1) + "/" + data.notificationQueue.size() + ")"
                : "";
        genericSubLabel.setText(notif.appName + countSuffix);

        long ageSec = Math.max(0L, (System.currentTimeMillis() - notif.postedTimeMs) / 1000L);
        genericTimeLabel.setVisibility(VISIBLE);
        genericTimeLabel.setText(ageSec < 60L ? "Now" : (ageSec / 60L) + "m");

        if (notif.isSensitive && prefs.isHideSensitiveOnLockEnabled()) {
            genericTitle.setText("New Notification");
            genericBody.setText(R.string.island_sensitive_hidden);
        } else if (!prefs.isNotifPreviewEnabled()) {
            genericTitle.setText(notif.appName);
            genericBody.setText(R.string.island_preview_disabled);
        } else {
            genericTitle.setText(notif.title);
            genericBody.setText(!TextUtils.isEmpty(notif.text) ? notif.text : "Tap Open to view");
        }
        genericActionRow.setVisibility(VISIBLE);
        boolean canReply = notif.replyRemoteInput != null && notif.replyIntent != null;
        btnGenericReply.setVisibility(canReply ? VISIBLE : GONE);
        if (canReply && !TextUtils.isEmpty(notif.replyLabel)) {
            btnGenericReply.setText(notif.replyLabel);
        } else {
            btnGenericReply.setText("Reply");
        }
        btnGenericDismiss.setVisibility(VISIBLE);
        if (notif.markReadIntent != null) {
            btnGenericDismiss.setText(!TextUtils.isEmpty(notif.markReadLabel) ? notif.markReadLabel : "Mark as read");
        } else {
            btnGenericDismiss.setText(R.string.island_dismiss);
        }
        btnGenericOpen.setVisibility(notif.contentIntent != null ? VISIBLE : GONE);
        btnGenericOpen.setText(R.string.island_open_app);
    }

    public void flashAlertBorder(int alertColorRes) {
        animatorController.playAlertBorderFlash(
                pillBackground,
                alertStrokePx,
                ContextCompat.getColor(getContext(), alertColorRes)
        );
    }
}
