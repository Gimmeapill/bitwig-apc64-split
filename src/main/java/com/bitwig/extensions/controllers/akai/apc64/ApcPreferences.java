package com.bitwig.extensions.controllers.akai.apc64;

import com.bitwig.extension.controller.api.Application;
import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.DocumentState;
import com.bitwig.extension.controller.api.Preferences;
import com.bitwig.extension.controller.api.SettableBooleanValue;
import com.bitwig.extension.controller.api.SettableEnumValue;
import com.bitwig.extension.controller.api.SettableStringValue;
import com.bitwig.extension.controller.api.Setting;
import com.bitwig.extensions.controllers.akai.apc.common.OrientationFollowType;
import com.bitwig.extensions.controllers.akai.apc.common.PanelLayout;
import com.bitwig.extensions.controllers.akai.apc.common.led.ColorLookup;
import com.bitwig.extensions.framework.di.Component;
import com.bitwig.extensions.framework.values.FocusMode;
import com.bitwig.extensions.framework.values.ValueObject;

@Component
public class ApcPreferences {

    public enum RowBehavior {
        SWITCH("Switch (Toggle)"),
        TRIGGER("Trigger (Momentary)"),
        PRESSURE("Pressure (Poly-AT)");

        private final String label;

        RowBehavior(final String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        public static RowBehavior fromLabel(final String label) {
            for (final RowBehavior b : values()) {
                if (b.label.equals(label)) {
                    return b;
                }
            }
            return SWITCH;
        }
    }

    public enum ControlScope {
        GLOBAL("Global (Project)"),
        TRACK("By Track (Selected)");

        private final String label;

        ControlScope(final String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        public static ControlScope fromLabel(final String label) {
            return TRACK.label.equals(label) ? TRACK : GLOBAL;
        }
    }

    public enum TouchstripSplitMode {
        OFF("Off (8 Standard)"),
        TRACK_GLOBAL("4 Track + 4 Global (Project)"),
        DEVICE_GLOBAL("4 Device + 4 Global (Project)");

        private final String label;

        TouchstripSplitMode(final String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        public static TouchstripSplitMode fromLabel(final String label) {
            for (final TouchstripSplitMode m : values()) {
                if (m.label.equals(label)) {
                    return m;
                }
            }
            return TRACK_GLOBAL;
        }
    }

    private static final String[] ROW_COUNT_OPTIONS = {
        "0 (Stock 8x8)", "1", "2", "3", "4", "5", "6", "7", "8 (All Controls)"
    };
    private static final String[] SCOPE_OPTIONS = {
        ControlScope.GLOBAL.getLabel(), ControlScope.TRACK.getLabel()
    };
    private static final String[] TOUCHSTRIP_MODE_OPTIONS = {"Device", "Volume", "Pan", "Sends", "Channel"};
    private static final String[] TOUCHSTRIP_SPLIT_OPTIONS = {
        TouchstripSplitMode.OFF.getLabel(),
        TouchstripSplitMode.TRACK_GLOBAL.getLabel(),
        TouchstripSplitMode.DEVICE_GLOBAL.getLabel()
    };
    private static final String[] GLOBAL_STRIP_PAGE_OPTIONS = {
        "Page 1", "Page 2", "Page 3", "Page 4", "Page 5", "Page 6", "Page 7", "Page 8"
    };
    private static final String[] BEHAVIOR_OPTIONS = {
        RowBehavior.SWITCH.getLabel(),
        RowBehavior.TRIGGER.getLabel(),
        RowBehavior.PRESSURE.getLabel()
    };
    private static final String[] LED_MODE_OPTIONS = {"Normal (Lit = On)", "Inverted (Lit = Off)"};
    private static final String[] COLOR_OPTIONS = {
        "Pink", "Violet", "Amber", "Orange", "Yellow", "Green", "Cyan", "Blue", "Red", "White"
    };

    private final ValueObject<OrientationFollowType> orientationFollow;
    private final ValueObject<PanelLayout> panelLayout = new ValueObject<>(PanelLayout.VERTICAL);
    private final SettableBooleanValue altModeWithShift;
    private final SettableBooleanValue tapPlayingToStop;
    private final SettableBooleanValue splitGridEnabledSetting;
    private final SettableStringValue gridMapSetting;
    private final SettableEnumValue splitRowCountSetting;
    private final SettableEnumValue controlScopeSetting;
    private final SettableEnumValue defaultTouchstripMode;
    private final SettableEnumValue touchstripSplitSetting;
    private final SettableEnumValue globalStripPageSetting;
    private final SettableEnumValue recordButtonAssignment;
    private final SettableEnumValue gridLayoutSettings;

    private final SettableEnumValue[] rowBehaviorSettings = new SettableEnumValue[8];
    private final SettableEnumValue[] rowLedSettings = new SettableEnumValue[8];
    private final SettableEnumValue[] rowColorSettings = new SettableEnumValue[8];

    private final RowBehavior[] rowBehaviors = new RowBehavior[8];
    private final boolean[] rowInverted = new boolean[8];
    private final int[] rowColors = new int[8];

    private boolean splitGridEnabled = false;
    private int splitRowCount = 4;
    private ControlScope controlScope = ControlScope.GLOBAL;
    private TouchstripSplitMode touchstripSplitMode = TouchstripSplitMode.OFF;
    private int globalStripPageIndex = 4; // 0-based -> Page 5 (avoids collision with Pad Pages 1-4)
    private PanelLayout bitwigPanelLayout;
    private FocusMode recordFocusMode = FocusMode.LAUNCHER;

    public ApcPreferences(final ControllerHost host, final Application application) {
        final Preferences preferences = host.getPreferences();
        orientationFollow = new ValueObject<>(OrientationFollowType.AUTOMATIC);
        gridLayoutSettings = preferences.getEnumSetting("Orientation determined by", "Grid Layout", new String[] {
                OrientationFollowType.AUTOMATIC.getLabel(),
                OrientationFollowType.FIXED_VERTICAL.getLabel(),
                OrientationFollowType.FIXED_HORIZONTAL.getLabel()
            },
            OrientationFollowType.FIXED_VERTICAL.getLabel());
        gridLayoutSettings.addValueObserver(newValue -> orientationFollow.set(OrientationFollowType.toType(newValue)));
        application.panelLayout().addValueObserver(this::handlePanelLayoutChanged);

        altModeWithShift = preferences.getBooleanSetting("Use as ALT trigger modifier", "Shift Button", true);
        altModeWithShift.markInterested();

        tapPlayingToStop = preferences.getBooleanSetting("Tap playing clip to stop", "Clip Launcher", true);
        tapPlayingToStop.markInterested();

        defaultTouchstripMode = preferences.getEnumSetting("Startup mode", "Touchstrips", TOUCHSTRIP_MODE_OPTIONS, "Device");
        defaultTouchstripMode.markInterested();

        orientationFollow.addValueObserver(newValue -> determinePanelLayout(orientationFollow.get()));

        // Per-project settings (stored inside each .bwproject, shown in Bitwig's Studio I/O panel)
        final DocumentState documentState = host.getDocumentState();

        splitGridEnabledSetting = documentState.getBooleanSetting("Enable Split Grid", "Split Grid", false);
        gridMapSetting = documentState.getStringSetting("Grid Map", "Split Grid", 48, "8 Clip rows (Stock 8x8)");
        if (gridMapSetting instanceof Setting s) {
            s.disable();
        }

        splitRowCountSetting = documentState.getEnumSetting("Bottom control rows", "Split Grid", ROW_COUNT_OPTIONS, "4");
        controlScopeSetting = documentState.getEnumSetting("Control scope", "Split Grid", SCOPE_OPTIONS,
            ControlScope.GLOBAL.getLabel());

        touchstripSplitSetting = documentState.getEnumSetting("4L / 4R split (in Device mode)", "Touchstrips",
            TOUCHSTRIP_SPLIT_OPTIONS, TouchstripSplitMode.OFF.getLabel());
        globalStripPageSetting = documentState.getEnumSetting("Right 4 Global Project page", "Touchstrips",
            GLOBAL_STRIP_PAGE_OPTIONS, "Page 5");

        // Per-row settings for all 8 grid rows (Row 1 = top .. Row 8 = bottom)
        final String[] defBehaviors = {
            RowBehavior.SWITCH.getLabel(), RowBehavior.SWITCH.getLabel(),
            RowBehavior.SWITCH.getLabel(), RowBehavior.SWITCH.getLabel(),
            RowBehavior.SWITCH.getLabel(), RowBehavior.SWITCH.getLabel(),
            RowBehavior.SWITCH.getLabel(), RowBehavior.TRIGGER.getLabel()
        };
        final String[] defLedModes = {
            "Normal (Lit = On)", "Normal (Lit = On)",
            "Normal (Lit = On)", "Normal (Lit = On)",
            "Inverted (Lit = Off)", "Inverted (Lit = Off)",
            "Inverted (Lit = Off)", "Normal (Lit = On)"
        };
        final String[] defColors = {"Green", "Cyan", "Blue", "White", "Pink", "Pink", "Violet", "Amber"};

        for (int r = 0; r < 8; r++) {
            final int rowIdx = r;
            final int rowNum = r + 1;
            final String category = "Split Row " + rowNum;
            rowBehaviors[r] = RowBehavior.fromLabel(defBehaviors[r]);
            rowInverted[r] = defLedModes[r].startsWith("Inverted");
            rowColors[r] = resolveColor(defColors[r]);

            final SettableEnumValue beh = documentState.getEnumSetting("Row " + rowNum + " — Behavior", category,
                BEHAVIOR_OPTIONS, defBehaviors[r]);
            beh.addValueObserver(v -> rowBehaviors[rowIdx] = RowBehavior.fromLabel(v));
            rowBehaviorSettings[r] = beh;

            final SettableEnumValue led = documentState.getEnumSetting("Row " + rowNum + " — LED", category,
                LED_MODE_OPTIONS, defLedModes[r]);
            led.addValueObserver(v -> rowInverted[rowIdx] = v != null && v.startsWith("Inverted"));
            rowLedSettings[r] = led;

            final SettableEnumValue col = documentState.getEnumSetting("Row " + rowNum + " — Color", category,
                COLOR_OPTIONS, defColors[r]);
            col.addValueObserver(v -> rowColors[rowIdx] = resolveColor(v));
            rowColorSettings[r] = col;
        }

        recordButtonAssignment = documentState.getEnumSetting("Record Button assignment",
            "Transport", new String[] {FocusMode.LAUNCHER.getDescriptor(), FocusMode.ARRANGER.getDescriptor()},
            recordFocusMode.getDescriptor());
        recordButtonAssignment.addValueObserver(value -> recordFocusMode = FocusMode.toMode(value));

        // Wire dynamic visibility & live Grid Map summary after all settings exist
        splitGridEnabledSetting.addValueObserver(val -> {
            splitGridEnabled = val;
            updateDocumentUi();
        });
        splitRowCountSetting.addValueObserver(val -> {
            splitRowCount = parseRowCount(val);
            updateDocumentUi();
        });
        controlScopeSetting.addValueObserver(val -> controlScope = ControlScope.fromLabel(val));
        touchstripSplitSetting.addValueObserver(val -> {
            touchstripSplitMode = TouchstripSplitMode.fromLabel(val);
            updateDocumentUi();
        });
        globalStripPageSetting.addValueObserver(val -> globalStripPageIndex = parsePageIndex(val));

        updateDocumentUi();
    }

    private void updateDocumentUi() {
        final int activeRows = splitGridEnabled ? splitRowCount : 0;
        final int firstControlRow = 8 - activeRows;

        setVisible(splitRowCountSetting, splitGridEnabled);
        setVisible(controlScopeSetting, splitGridEnabled);
        setVisible(globalStripPageSetting, touchstripSplitMode != TouchstripSplitMode.OFF);

        for (int r = 0; r < 8; r++) {
            final boolean showRow = activeRows > 0 && r >= firstControlRow;
            setVisible(rowBehaviorSettings[r], showRow);
            setVisible(rowLedSettings[r], showRow);
            setVisible(rowColorSettings[r], showRow);
        }

        gridMapSetting.set(buildGridMapSummary(activeRows));
    }

    private static String buildGridMapSummary(final int activeRows) {
        if (activeRows <= 0) {
            return "8 Clip rows (Stock 8x8)";
        }
        final int clipRows = 8 - activeRows;
        final int firstRow = clipRows + 1;
        if (activeRows <= 4) {
            final StringBuilder sb = new StringBuilder();
            sb.append(clipRows).append(clipRows == 1 ? " Clip | " : " Clips | ");
            for (int i = 0; i < activeRows; i++) {
                if (i > 0) {
                    sb.append(' ');
                }
                sb.append('R').append(firstRow + i).append(":P").append(i + 1);
            }
            return sb.toString();
        }
        return clipRows + (clipRows == 1 ? " Clip | " : " Clips | ")
            + "R" + firstRow + ":P1 .. R8:P" + activeRows;
    }

    private static void setVisible(final Object setting, final boolean visible) {
        if (setting instanceof Setting s) {
            if (visible) {
                s.show();
            } else {
                s.hide();
            }
        }
    }

    private static int resolveColor(final String name) {
        if (name == null) {
            return 21;
        }
        return switch (name) {
            case "Pink" -> Math.max(1, ColorLookup.toColor(0.945f, 0.357f, 0.710f));
            case "Violet" -> Math.max(1, ColorLookup.toColor(0.608f, 0.365f, 0.898f));
            case "Amber" -> 9;
            case "Orange" -> Math.max(1, ColorLookup.toColor(1.0f, 0.35f, 0.0f));
            case "Yellow" -> 13;
            case "Green" -> 21;
            case "Cyan" -> 37;
            case "Blue" -> 45;
            case "Red" -> 5;
            case "White" -> 3;
            default -> 21;
        };
    }

    private static int parseRowCount(final String val) {
        if (val == null || val.isEmpty()) {
            return 4;
        }
        final char c = val.charAt(0);
        if (c >= '0' && c <= '8') {
            return c - '0';
        }
        return 4;
    }

    private static int parsePageIndex(final String val) {
        if (val != null && val.startsWith("Page ")) {
            try {
                final int n = Integer.parseInt(val.substring(5).trim());
                return Math.max(0, Math.min(7, n - 1));
            } catch (final NumberFormatException ignored) {
            }
        }
        return 4;
    }

    private void handlePanelLayoutChanged(final String layout) {
        if (layout.equals("MIX")) {
            bitwigPanelLayout = PanelLayout.VERTICAL;
        } else if (layout.equals("ARRANGE")) {
            bitwigPanelLayout = PanelLayout.HORIZONTAL;
        } else {
            bitwigPanelLayout = PanelLayout.VERTICAL;
        }
        determinePanelLayout(orientationFollow.get());
    }

    public SettableEnumValue getGridLayoutSettings() {
        return gridLayoutSettings;
    }

    public SettableBooleanValue getAltModeWithShift() {
        return altModeWithShift;
    }

    public boolean useShiftForAltMode() {
        return altModeWithShift.get();
    }

    public boolean isTapPlayingToStop() {
        return tapPlayingToStop.get();
    }

    public SettableBooleanValue getSplitGridEnabledSetting() {
        return splitGridEnabledSetting;
    }

    public boolean isSplitGridEnabled() {
        return splitGridEnabled;
    }

    public boolean toggleSplitGrid() {
        final boolean next = !splitGridEnabled;
        splitGridEnabled = next;
        splitGridEnabledSetting.set(next);
        updateDocumentUi();
        return next;
    }

    public SettableEnumValue getSplitRowCountSetting() {
        return splitRowCountSetting;
    }

    public int getSplitRowCount() {
        return splitRowCount;
    }

    public int getEffectiveSplitRowCount() {
        return splitGridEnabled ? splitRowCount : 0;
    }

    public ControlScope getControlScope() {
        return controlScope;
    }

    public SettableEnumValue getDefaultTouchstripMode() {
        return defaultTouchstripMode;
    }

    public SettableEnumValue getTouchstripSplitSetting() {
        return touchstripSplitSetting;
    }

    public TouchstripSplitMode getTouchstripSplitMode() {
        return touchstripSplitMode;
    }

    public SettableEnumValue getGlobalStripPageSetting() {
        return globalStripPageSetting;
    }

    public int getGlobalStripPageIndex() {
        return globalStripPageIndex;
    }

    public RowBehavior getRowBehavior(final int gridRowIdx) {
        return rowBehaviors[Math.max(0, Math.min(7, gridRowIdx))];
    }

    public boolean isRowInverted(final int gridRowIdx) {
        return rowInverted[Math.max(0, Math.min(7, gridRowIdx))];
    }

    public int getRowColor(final int gridRowIdx) {
        return rowColors[Math.max(0, Math.min(7, gridRowIdx))];
    }

    public FocusMode getRecordFocusMode() {
        return recordFocusMode;
    }

    public ValueObject<PanelLayout> getPanelLayout() {
        return panelLayout;
    }

    private void determinePanelLayout(final OrientationFollowType followType) {
        if (followType == OrientationFollowType.FIXED_VERTICAL) {
            panelLayout.set(PanelLayout.VERTICAL);
        } else if (followType == OrientationFollowType.FIXED_HORIZONTAL) {
            panelLayout.set(PanelLayout.HORIZONTAL);
        } else {
            panelLayout.set(bitwigPanelLayout);
        }
    }
}
