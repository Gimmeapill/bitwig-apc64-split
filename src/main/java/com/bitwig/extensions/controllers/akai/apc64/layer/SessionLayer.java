package com.bitwig.extensions.controllers.akai.apc64.layer;

import com.bitwig.extension.controller.api.ClipLauncherSlot;
import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.CursorRemoteControlsPage;
import com.bitwig.extension.controller.api.CursorTrack;
import com.bitwig.extension.controller.api.RemoteControl;
import com.bitwig.extension.controller.api.Track;
import com.bitwig.extension.controller.api.TrackBank;
import com.bitwig.extension.controller.api.Transport;
import com.bitwig.extensions.controllers.akai.apc.common.AbstractSessionLayer;
import com.bitwig.extensions.controllers.akai.apc.common.PanelLayout;
import com.bitwig.extensions.controllers.akai.apc.common.control.RgbButton;
import com.bitwig.extensions.controllers.akai.apc.common.led.LedBehavior;
import com.bitwig.extensions.controllers.akai.apc.common.led.RgbLightState;
import com.bitwig.extensions.controllers.akai.apc64.Apc64MidiProcessor;
import com.bitwig.extensions.controllers.akai.apc64.ApcPreferences;
import com.bitwig.extensions.controllers.akai.apc64.FocusClip;
import com.bitwig.extensions.controllers.akai.apc64.HardwareElements;
import com.bitwig.extensions.controllers.akai.apc64.ModifierStates;
import com.bitwig.extensions.controllers.akai.apc64.ViewControl;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.di.Inject;
import com.bitwig.extensions.framework.di.PostConstruct;

public class SessionLayer extends AbstractSessionLayer {

    private final ControllerHost host;
    private final ApcPreferences preferences;
    @Inject
    private ViewControl viewControl;
    @Inject
    private Transport transport;
    @Inject
    private ModifierStates modifiers;
    @Inject
    private Apc64MidiProcessor midiProcessor;
    @Inject
    private FocusClip focusClip;

    private final Layer horizontalLayer;
    private final Layer verticalLayer;
    private final Layer splitLayer;
    private TrackBank trackBank;
    private PanelLayout panelLayout;

    // 8 Remote Controls Pages (8 params each = up to 64 pads) for both Project (Global) and Selected Track
    private final CursorRemoteControlsPage[] projectPages = new CursorRemoteControlsPage[8];
    private final CursorRemoteControlsPage[] trackPages = new CursorRemoteControlsPage[8];
    private final boolean[][] padHeld = new boolean[8][8];
    private final boolean[][] padLatched = new boolean[8][8];
    private final int[][] padPressure = new int[8][8];

    public SessionLayer(final Layers layers, final ControllerHost host, final ApcPreferences preferences) {
        super(layers);
        this.horizontalLayer = new Layer(layers, "HORIZONTAL_LAYER");
        this.verticalLayer = new Layer(layers, "VERTICAL_LAYER");
        this.splitLayer = new Layer(layers, "SPLIT_GRID_LAYER");
        this.host = host;
        this.preferences = preferences;

        panelLayout = this.preferences.getPanelLayout().get();
        this.preferences.getPanelLayout().addValueObserver(this::handlePanelLayoutChange);
        this.preferences.getSplitGridEnabledSetting().addValueObserver(val -> updateSubLayers());
        this.preferences.getSplitRowCountSetting().addValueObserver(val -> updateSubLayers());
    }

    private void handlePanelLayoutChange(final PanelLayout layoutNew) {
        panelLayout = layoutNew;
        updateSubLayers();
    }

    private void updateSubLayers() {
        if (!isActive()) {
            horizontalLayer.setIsActive(false);
            verticalLayer.setIsActive(false);
            splitLayer.setIsActive(false);
            return;
        }
        if (preferences.getEffectiveSplitRowCount() > 0) {
            horizontalLayer.setIsActive(false);
            verticalLayer.setIsActive(false);
            splitLayer.setIsActive(true);
        } else {
            splitLayer.setIsActive(false);
            horizontalLayer.setIsActive(panelLayout == PanelLayout.HORIZONTAL);
            verticalLayer.setIsActive(panelLayout == PanelLayout.VERTICAL);
        }
    }

    @PostConstruct
    public void init(final HardwareElements hwElements) {
        initRemoteControlPages();
        initClipControl(hwElements, 8);
        initPolyAftertouch();
    }

    private void initRemoteControlPages() {
        final Track rootTrack = host.getProject().getRootTrackGroup();
        final CursorTrack cursorTrack = viewControl.getCursorTrack();

        for (int p = 0; p < 8; p++) {
            final int pageIdx = p;
            projectPages[p] = rootTrack.createCursorRemoteControlsPage("APC64_SPLIT_PROJ_P" + (p + 1), 8, null);
            projectPages[p].selectedPageIndex().markInterested();
            projectPages[p].pageCount().addValueObserver(count -> {
                if (count > pageIdx && projectPages[pageIdx].selectedPageIndex().get() != pageIdx) {
                    projectPages[pageIdx].selectedPageIndex().set(pageIdx);
                }
            });

            trackPages[p] = cursorTrack.createCursorRemoteControlsPage("APC64_SPLIT_TRK_P" + (p + 1), 8, null);
            trackPages[p].selectedPageIndex().markInterested();
            trackPages[p].pageCount().addValueObserver(count -> {
                if (count > pageIdx && trackPages[pageIdx].selectedPageIndex().get() != pageIdx) {
                    trackPages[pageIdx].selectedPageIndex().set(pageIdx);
                }
            });

            for (int col = 0; col < 8; col++) {
                final RemoteControl projParam = projectPages[p].getParameter(col);
                projParam.exists().markInterested();
                projParam.value().markInterested();
                projParam.setIndication(true);

                final RemoteControl trkParam = trackPages[p].getParameter(col);
                trkParam.exists().markInterested();
                trkParam.value().markInterested();
                trkParam.setIndication(true);
            }
        }
    }

    private boolean isControlRow(final int sceneIndex) {
        final int splitRows = preferences.getEffectiveSplitRowCount();
        return splitRows > 0 && sceneIndex >= (8 - splitRows);
    }

    // Active control rows map sequentially from top active control row -> Page 1, next -> Page 2, etc.
    private int controlPageIndex(final int sceneIndex) {
        final int firstControlRow = 8 - preferences.getEffectiveSplitRowCount();
        return Math.max(0, Math.min(7, sceneIndex - firstControlRow));
    }

    private RemoteControl getRemoteControl(final int sceneIndex, final int col) {
        final int pageIdx = controlPageIndex(sceneIndex);
        final CursorRemoteControlsPage[] pages =
            preferences.getControlScope() == ApcPreferences.ControlScope.TRACK ? trackPages : projectPages;
        return pages[pageIdx].getParameter(col);
    }

    private void initClipControl(final HardwareElements hwElements, final int numberOfScenes) {
        clipLauncherOverdub = transport.isClipLauncherOverdubEnabled();
        clipLauncherOverdub.markInterested();
        transport.isPlaying().markInterested();

        trackBank = viewControl.getTrackBank();
        markTrackBank(trackBank);
        trackBank.setShouldShowClipLauncherFeedback(true);

        for (int i = 0; i < 8; i++) {
            final int trackIndex = i;
            final Track track = trackBank.getItemAt(trackIndex);
            markTrack(track);
            for (int j = 0; j < numberOfScenes; j++) {
                final int sceneIndex = j;
                final ClipLauncherSlot slot = track.clipLauncherSlotBank().getItemAt(sceneIndex);
                prepareSlot(slot, sceneIndex, trackIndex);

                final RgbButton button = hwElements.getGridButton(sceneIndex, trackIndex);
                button.bindPressed(verticalLayer, () -> handleSlotPressed(slot, track));
                button.bindRelease(verticalLayer, () -> handleSlotReleased(slot));
                button.bindLight(verticalLayer, () -> getState(track, slot, trackIndex, sceneIndex));

                final RgbButton horizontalButton = hwElements.getGridButton(trackIndex, sceneIndex);
                horizontalButton.bindPressed(horizontalLayer, () -> handleSlotPressed(slot, track));
                horizontalButton.bindRelease(horizontalLayer, () -> handleSlotReleased(slot));
                horizontalButton.bindLight(horizontalLayer, () -> getState(track, slot, trackIndex, sceneIndex));

                // Split layer: top (8 - splitRowCount) rows = Clip Launcher, bottom splitRowCount rows = Remote Controls
                button.bindPressed(splitLayer, () -> handleSplitPressed(sceneIndex, trackIndex, slot, track));
                button.bindRelease(splitLayer, () -> handleSplitReleased(sceneIndex, trackIndex, slot));
                button.bindLight(splitLayer, () -> getSplitLight(sceneIndex, trackIndex, slot, track));
            }
        }
    }

    private void handleSplitPressed(final int sceneIndex, final int col, final ClipLauncherSlot slot, final Track track) {
        if (!isControlRow(sceneIndex)) {
            handleSlotPressed(slot, track);
            return;
        }
        final RemoteControl param = getRemoteControl(sceneIndex, col);
        if (!param.exists().get()) {
            return;
        }
        padHeld[sceneIndex][col] = true;
        final ApcPreferences.RowBehavior behavior = preferences.getRowBehavior(sceneIndex);
        switch (behavior) {
            case SWITCH -> {
                final double cur = param.value().get();
                param.setImmediately(cur > 0.5 ? 0.0 : 1.0);
            }
            case TRIGGER -> {
                if (modifiers.isShift()) {
                    padLatched[sceneIndex][col] = !padLatched[sceneIndex][col];
                    param.setImmediately(padLatched[sceneIndex][col] ? 1.0 : 0.0);
                } else {
                    padLatched[sceneIndex][col] = false;
                    param.setImmediately(1.0);
                }
            }
            case PRESSURE -> {
                if (padPressure[sceneIndex][col] == 0) {
                    param.setImmediately(0.05);
                }
            }
        }
    }

    private void handleSplitReleased(final int sceneIndex, final int col, final ClipLauncherSlot slot) {
        if (!isControlRow(sceneIndex)) {
            handleSlotReleased(slot);
            return;
        }
        padHeld[sceneIndex][col] = false;
        padPressure[sceneIndex][col] = 0;
        final RemoteControl param = getRemoteControl(sceneIndex, col);
        if (!param.exists().get()) {
            return;
        }
        final ApcPreferences.RowBehavior behavior = preferences.getRowBehavior(sceneIndex);
        if (behavior == ApcPreferences.RowBehavior.TRIGGER && !padLatched[sceneIndex][col]) {
            param.setImmediately(0.0);
        } else if (behavior == ApcPreferences.RowBehavior.PRESSURE) {
            param.setImmediately(0.0);
        }
    }

    private RgbLightState getSplitLight(final int sceneIndex, final int col, final ClipLauncherSlot slot, final Track track) {
        if (!isControlRow(sceneIndex)) {
            return getState(track, slot, col, sceneIndex);
        }
        final RemoteControl param = getRemoteControl(sceneIndex, col);
        if (!param.exists().get()) {
            return RgbLightState.OFF;
        }
        final int color = preferences.getRowColor(sceneIndex);
        final ApcPreferences.RowBehavior behavior = preferences.getRowBehavior(sceneIndex);
        if (behavior == ApcPreferences.RowBehavior.PRESSURE) {
            final int p = padPressure[sceneIndex][col];
            if (p > 64) {
                return RgbLightState.WHITE_BRIGHT;
            }
            return p > 5 || padHeld[sceneIndex][col]
                ? RgbLightState.of(color, LedBehavior.FULL)
                : RgbLightState.of(color, LedBehavior.LIGHT_10);
        }
        final boolean isOn = param.value().get() > 0.5;
        final boolean lit = preferences.isRowInverted(sceneIndex) ? !isOn : isOn;
        return lit
            ? RgbLightState.of(color, LedBehavior.FULL)
            : RgbLightState.of(color, LedBehavior.LIGHT_10);
    }

    private void initPolyAftertouch() {
        // APC64 grid MIDI notes 0..63: bottom row (sceneIndex=7) = 0..7 .. top row (sceneIndex=0) = 56..63
        midiProcessor.addPolyAftertouchListener((note, pressure) -> {
            if (!splitLayer.isActive() || note < 0 || note >= 64) {
                return;
            }
            final int sceneIndex = 7 - (note / 8);
            final int col = note % 8;
            if (!isControlRow(sceneIndex)) {
                return;
            }
            if (preferences.getRowBehavior(sceneIndex) != ApcPreferences.RowBehavior.PRESSURE) {
                return;
            }
            padPressure[sceneIndex][col] = pressure;
            final RemoteControl param = getRemoteControl(sceneIndex, col);
            if (param.exists().get()) {
                param.set(pressure, 128);
            }
        });
    }

    @Override
    protected boolean isPlaying() {
        return transport.isPlaying().get();
    }

    @Override
    protected boolean isShiftHeld() {
        return modifiers.isShift();
    }

    private void handleSlotPressed(final ClipLauncherSlot slot, final Track track) {
        if (modifiers.getAltActive().get()) {
            slot.launchAlt();
        } else if (modifiers.isShift()) {
            if (modifiers.isDuplicate()) {
                track.selectInMixer();
                sequence(slot, () -> focusClip.duplicateContent());
            } else if (modifiers.isClear()) {
                if (slot.hasContent().get()) {
                    track.selectInMixer();
                    sequence(slot, () -> focusClip.clearSteps());
                }
            } else {
                slot.select();
            }
        } else if (modifiers.isClear()) {
            slot.deleteObject();
        } else if (modifiers.isDuplicate()) {
            slot.duplicateClip();
        } else if (modifiers.getQuantizeActive().get()) {
            if (slot.hasContent().get()) {
                track.selectInMixer();
                sequence(slot, () -> focusClip.quantize(1.0));
            }
        } else if (preferences.isTapPlayingToStop()
            && (slot.isPlaying().get() || slot.isPlaybackQueued().get())) {
            track.stop();
        } else {
            slot.launch();
        }
    }

    private void sequence(final ClipLauncherSlot slot, final Runnable action) {
        slot.select();
        host.scheduleTask(() -> {
            host.scheduleTask(action, 40);
        }, 40);
    }

    private void handleSlotReleased(final ClipLauncherSlot slot) {
        if (modifiers.getAltActive().get()) {
            slot.launchReleaseAlt();
        } else {
            slot.launchRelease();
        }
    }

    @Override
    protected void onActivate() {
        super.onActivate();
        updateSubLayers();
    }

    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        horizontalLayer.setIsActive(false);
        verticalLayer.setIsActive(false);
        splitLayer.setIsActive(false);
    }
}
