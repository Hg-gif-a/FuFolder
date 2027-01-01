package com.dsh.folderstyle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** All controls for one target. Changes are pushed to the host immediately. */
public final class StyleEditorView extends LinearLayout {
    public interface Callback {
        void onStyleChanged(Style style);
    }

    private interface ColorCallback {
        void onColor(int color);
    }

    private static final int[] SWATCHES = {
            0xFFFFFFFF, 0xFF000000, 0xFFF2F2F2, 0xFF8E8E93,
            0xFFFF3B30, 0xFFFF2D55, 0xFFFF9500, 0xFFFFCC00,
            0xFF34C759, 0xFF30B0C7, 0xFF007AFF, 0xFFAF52DE,
            0xFFFFB6C8, 0xFFFFE0B2, 0xFFB3E5FC, 0xFFC8E6C9
    };

    private final Activity activity;
    private final Callback callback;
    private final int category;

    private Style style = new Style();
    private boolean updating;
    private boolean initialized;

    private Spinner presetSpinner;
    private Spinner modeSpinner;
    private Spinner imageScaleSpinner;
    private Button colorButton;
    private Button color2Button;
    private Button strokeColorButton;
    private Button imageButton;
    private Button clearImageButton;
    private CheckBox ninePatchCheck;
    private SeekBar opacitySeek;
    private SeekBar cornerSeek;
    private SeekBar strokeSeek;
    private SeekBar insetSeek;
    private SeekBar angleSeek;
    private CheckBox cornerFollow;
    private TextView opacityLabel;
    private TextView cornerLabel;
    private TextView strokeLabel;
    private TextView insetLabel;
    private TextView angleLabel;
    private TextView colorRowLabel;
    private LinearLayout colorRow;
    private LinearLayout gradientColorRow;
    private LinearLayout gradientAngleRow;
    private LinearLayout imageRow;
    private LinearLayout imageScaleRow;
    private LinearLayout detailsContainer;
    private TextView systemHint;

    public StyleEditorView(Activity activity, Callback callback, int category) {
        super(activity);
        this.activity = activity;
        this.callback = callback;
        this.category = category;
        setOrientation(VERTICAL);
        build();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private void build() {
        // Preset
        presetSpinner = new Spinner(activity);
        List<String> presetNames = new ArrayList<>();
        for (Presets.Preset p : Presets.all()) presetNames.add(p.name);
        presetNames.add(Presets.CUSTOM_NAME);
        ArrayAdapter<String> presetAdapter = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item, presetNames);
        presetAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        presetSpinner.setAdapter(presetAdapter);
        addView(row("预设", presetSpinner));

        // Mode
        modeSpinner = new Spinner(activity);
        ArrayAdapter<String> modeAdapter = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item,
                new String[]{"跟随系统", "纯色", "渐变", "自定义图片"});
        modeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        modeSpinner.setAdapter(modeAdapter);
        addView(row("背景方式", modeSpinner));

        systemHint = new TextView(activity);
        systemHint.setText("当前使用系统默认外观，不会修改这个目标。选择一个预设或切换背景方式来开始自定义。");
        systemHint.setTextSize(13);
        systemHint.setPadding(0, (int) dp(4), 0, (int) dp(8));
        addView(systemHint);

        detailsContainer = new LinearLayout(activity);
        detailsContainer.setOrientation(VERTICAL);
        addView(detailsContainer);

        TextView replaceHint = new TextView(activity);
        replaceHint.setText("自定义背景会完整替换系统文件夹原背景（含系统模糊/半透明底色），不再叠加；选“跟随系统”才恢复系统外观。");
        replaceHint.setTextSize(12);
        replaceHint.setPadding(0, 0, 0, (int) dp(8));
        detailsContainer.addView(replaceHint);

        // Color / gradient start color
        colorButton = new Button(activity);
        colorButton.setAllCaps(false);
        colorButton.setOnClickListener(v -> pickColor(style.color, "背景颜色", c -> {
            style.color = c;
            markCustom();
            updateControls();
            notifyChanged();
        }));
        colorRow = row("背景颜色", colorButton);
        colorRowLabel = (TextView) colorRow.getChildAt(0);
        detailsContainer.addView(colorRow);

        // Gradient end color
        color2Button = new Button(activity);
        color2Button.setAllCaps(false);
        color2Button.setOnClickListener(v -> pickColor(style.color2, "渐变结束色", c -> {
            style.color2 = c;
            markCustom();
            updateControls();
            notifyChanged();
        }));
        gradientColorRow = row("渐变结束色", color2Button);
        detailsContainer.addView(gradientColorRow);

        // Gradient angle
        angleSeek = new SeekBar(activity);
        angleSeek.setMax(360);
        angleLabel = new TextView(activity);
        angleLabel.setMinWidth((int) dp(48));
        angleLabel.setGravity(Gravity.END);
        angleSeek.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !updating) {
                    style.angle = progress;
                    angleLabel.setText(progress + "°");
                    markCustom();
                    notifyChanged();
                }
            }
        });
        gradientAngleRow = new LinearLayout(activity);
        gradientAngleRow.setOrientation(HORIZONTAL);
        gradientAngleRow.setGravity(Gravity.CENTER_VERTICAL);
        gradientAngleRow.addView(label("渐变角度"), new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        gradientAngleRow.addView(angleSeek, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f));
        gradientAngleRow.addView(angleLabel);
        detailsContainer.addView(gradientAngleRow);

        // Image picker
        LinearLayout imageButtons = new LinearLayout(activity);
        imageButtons.setOrientation(HORIZONTAL);
        imageButtons.setGravity(Gravity.CENTER_VERTICAL);
        imageButton = new Button(activity);
        imageButton.setAllCaps(false);
        imageButton.setOnClickListener(v -> {
            if (activity instanceof MainActivity) ((MainActivity) activity).pickImage();
        });
        clearImageButton = new Button(activity);
        clearImageButton.setAllCaps(false);
        clearImageButton.setText("清除");
        clearImageButton.setOnClickListener(v -> {
            style.image = "";
            markCustom();
            updateControls();
            notifyChanged();
        });
        imageButtons.addView(imageButton, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        imageButtons.addView(clearImageButton, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        imageRow = row("背景图片", imageButtons);
        detailsContainer.addView(imageRow);

        imageScaleSpinner = new Spinner(activity);
        ArrayAdapter<String> scaleAdapter = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item,
                new String[]{"居中裁剪", "拉伸填满", "适应留白"});
        scaleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        imageScaleSpinner.setAdapter(scaleAdapter);
        imageScaleSpinner.setOnItemSelectedListener(new SimpleItemSelected() {
            @Override
            public void onItemSelected(int position) {
                if (!updating && initialized) {
                    style.imageScale = position;
                    markCustom();
                    notifyChanged();
                }
            }
        });
        imageScaleRow = row("图片缩放", imageScaleSpinner);
        detailsContainer.addView(imageScaleRow);

        ninePatchCheck = new CheckBox(activity);
        ninePatchCheck.setText("使用安卓点九图（.9.png）");
        ninePatchCheck.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updating) return;
            style.ninePatch = isChecked;
            markCustom();
            updateControls();
            notifyChanged();
        });
        detailsContainer.addView(ninePatchCheck);

        // Opacity
        opacitySeek = new SeekBar(activity);
        opacitySeek.setMax(100);
        opacityLabel = new TextView(activity);
        opacityLabel.setMinWidth((int) dp(48));
        opacityLabel.setGravity(Gravity.END);
        opacitySeek.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !updating) {
                    style.opacity = progress;
                    opacityLabel.setText(progress + "%");
                    markCustom();
                    notifyChanged();
                }
            }
        });
        detailsContainer.addView(seekRow("不透明度", opacitySeek, opacityLabel));

        // Corner
        cornerFollow = new CheckBox(activity);
        cornerFollow.setText("跟随系统圆角");
        cornerFollow.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updating) return;
            if (isChecked) {
                style.cornerDp = -1;
                cornerSeek.setEnabled(false);
                cornerLabel.setText("跟随系统");
            } else {
                cornerSeek.setEnabled(true);
                style.cornerDp = Math.max(0, cornerSeek.getProgress());
                cornerLabel.setText(style.cornerDp + "dp");
            }
            markCustom();
            notifyChanged();
        });
        detailsContainer.addView(cornerFollow);

        cornerSeek = new SeekBar(activity);
        cornerSeek.setMax(48);
        cornerLabel = new TextView(activity);
        cornerLabel.setMinWidth((int) dp(76));
        cornerLabel.setGravity(Gravity.END);
        cornerSeek.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !updating) {
                    if (cornerFollow.isChecked()) return;
                    style.cornerDp = progress;
                    cornerLabel.setText(progress + "dp");
                    markCustom();
                    notifyChanged();
                }
            }
        });
        detailsContainer.addView(seekRow("圆角", cornerSeek, cornerLabel));

        // Stroke color
        strokeColorButton = new Button(activity);
        strokeColorButton.setAllCaps(false);
        strokeColorButton.setOnClickListener(v -> pickColor(style.strokeColor, "描边颜色", c -> {
            style.strokeColor = c;
            markCustom();
            updateControls();
            notifyChanged();
        }));
        detailsContainer.addView(row("描边颜色", strokeColorButton));

        // Stroke width
        strokeSeek = new SeekBar(activity);
        strokeSeek.setMax(8);
        strokeLabel = new TextView(activity);
        strokeLabel.setMinWidth((int) dp(48));
        strokeLabel.setGravity(Gravity.END);
        strokeSeek.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !updating) {
                    style.strokeWidthDp = progress;
                    strokeLabel.setText(progress + "dp");
                    markCustom();
                    notifyChanged();
                }
            }
        });
        detailsContainer.addView(seekRow("描边宽度", strokeSeek, strokeLabel));

        // Inset
        insetSeek = new SeekBar(activity);
        insetSeek.setMax(12);
        insetLabel = new TextView(activity);
        insetLabel.setMinWidth((int) dp(48));
        insetLabel.setGravity(Gravity.END);
        insetSeek.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !updating) {
                    style.insetDp = progress;
                    insetLabel.setText(progress + "dp");
                    markCustom();
                    notifyChanged();
                }
            }
        });
        detailsContainer.addView(seekRow("内边距", insetSeek, insetLabel));

        presetSpinner.setOnItemSelectedListener(new SimpleItemSelected() {
            @Override
            public void onItemSelected(int position) {
                if (updating || !initialized) return;
                List<Presets.Preset> list = Presets.all();
                if (position < list.size()) {
                    Style selected = list.get(position).style.copy();
                    setStyleInternal(selected);
                    notifyChanged();
                } else {
                    style.preset = Presets.CUSTOM_ID;
                    notifyChanged();
                }
            }
        });

        modeSpinner.setOnItemSelectedListener(new SimpleItemSelected() {
            @Override
            public void onItemSelected(int position) {
                if (updating || !initialized) return;
                style.mode = position;
                if (position == Style.MODE_SYSTEM) {
                    style.preset = "system";
                } else if ("system".equals(style.preset)) {
                    style.preset = Presets.CUSTOM_ID;
                }
                updateControls();
                notifyChanged();
            }
        });
    }

    private void setStyleInternal(Style s) {
        updating = true;
        style = s.copy();
        updateControls();
        updating = false;
    }

    public void setStyle(Style s) {
        setStyleInternal(s == null ? new Style() : s);
        initialized = true;
    }

    public Style getStyle() {
        return style;
    }

    public void setImage(String fileName) {
        setImage(fileName, style.ninePatch);
    }

    public void setImage(String fileName, boolean ninePatchHint) {
        style.image = fileName == null ? "" : fileName;
        style.mode = Style.MODE_IMAGE;
        style.ninePatch = ninePatchHint;
        style.preset = Presets.CUSTOM_ID;
        updateControls();
        notifyChanged();
    }

    private void notifyChanged() {
        callback.onStyleChanged(style.copy());
    }

    private void markCustom() {
        style.preset = Presets.CUSTOM_ID;
        updating = true;
        presetSpinner.setSelection(Presets.all().size(), false);
        updating = false;
    }

    private void updateControls() {
        updating = true;
        // preset spinner
        int presetIndex = Presets.all().size();
        for (int i = 0; i < Presets.all().size(); i++) {
            if (Presets.all().get(i).id.equals(style.preset)) {
                presetIndex = i;
                break;
            }
        }
        presetSpinner.setSelection(presetIndex, false);
        modeSpinner.setSelection(style.mode, false);

        boolean isSystem = style.mode == Style.MODE_SYSTEM;
        systemHint.setVisibility(isSystem ? VISIBLE : GONE);
        detailsContainer.setVisibility(isSystem ? GONE : VISIBLE);

        colorRow.setVisibility(style.mode == Style.MODE_COLOR || style.mode == Style.MODE_GRADIENT ? VISIBLE : GONE);
        colorRowLabel.setText(style.mode == Style.MODE_GRADIENT ? "渐变起始色" : "背景颜色");
        gradientColorRow.setVisibility(style.mode == Style.MODE_GRADIENT ? VISIBLE : GONE);
        gradientAngleRow.setVisibility(style.mode == Style.MODE_GRADIENT ? VISIBLE : GONE);
        imageRow.setVisibility(style.mode == Style.MODE_IMAGE ? VISIBLE : GONE);
        imageScaleRow.setVisibility(style.mode == Style.MODE_IMAGE && !style.ninePatch ? VISIBLE : GONE);
        ninePatchCheck.setVisibility(style.mode == Style.MODE_IMAGE ? VISIBLE : GONE);
        ninePatchCheck.setChecked(style.ninePatch);

        colorButton.setText(Style.colorText(style.color));
        color2Button.setText(Style.colorText(style.color2));
        strokeColorButton.setText(Style.colorText(style.strokeColor));
        styleColorButton(colorButton, style.color);
        styleColorButton(color2Button, style.color2);
        styleColorButton(strokeColorButton, style.strokeColor);

        imageButton.setText(style.image == null || style.image.isEmpty()
                ? "选择图片" : "更换图片");
        clearImageButton.setVisibility(style.image == null || style.image.isEmpty() ? GONE : VISIBLE);
        imageScaleSpinner.setSelection(style.imageScale, false);

        opacitySeek.setProgress(style.opacity);
        opacityLabel.setText(style.opacity + "%");
        if (style.cornerDp < 0) {
            cornerFollow.setChecked(true);
            cornerSeek.setEnabled(false);
            cornerSeek.setProgress(16);
            cornerLabel.setText("跟随系统");
        } else {
            cornerFollow.setChecked(false);
            cornerSeek.setEnabled(true);
            cornerSeek.setProgress(Math.min(48, style.cornerDp));
            cornerLabel.setText(style.cornerDp + "dp");
        }
        strokeSeek.setProgress(style.strokeWidthDp);
        strokeLabel.setText(style.strokeWidthDp + "dp");
        insetSeek.setProgress(style.insetDp);
        insetLabel.setText(style.insetDp + "dp");
        angleSeek.setProgress(style.angle);
        angleLabel.setText(style.angle + "°");
        updating = false;
    }

    private void styleColorButton(Button b, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(6));
        g.setStroke(Math.max(1, (int) dp(1)), 0x55FFFFFF);
        b.setBackground(g);
        int luminance = (int) (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color));
        b.setTextColor(Color.alpha(color) < 128 ? 0xFFFFFFFF : (luminance > 150 ? 0xFF111111 : 0xFFFFFFFF));
        b.setTextSize(12);
        b.setPadding((int) dp(4), (int) dp(6), (int) dp(4), (int) dp(6));
    }

    private void pickColor(int initial, String title, ColorCallback callback) {
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(VERTICAL);
        content.setPadding((int) dp(16), (int) dp(8), (int) dp(16), 0);

        EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("#AARRGGBB 或 #RRGGBB");
        input.setText(Style.colorText(initial));
        content.addView(input);

        GridLayout grid = new GridLayout(activity);
        grid.setColumnCount(4);
        grid.setPadding(0, (int) dp(10), 0, 0);
        for (int c : SWATCHES) {
            View swatch = new View(activity);
            GradientDrawable d = new GradientDrawable();
            d.setColor(c);
            d.setCornerRadius(dp(6));
            d.setStroke(1, 0x55FFFFFF);
            swatch.setBackground(d);
            swatch.setOnClickListener(v -> input.setText(Style.colorText(c)));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = (int) dp(40);
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins((int) dp(3), (int) dp(3), (int) dp(3), (int) dp(3));
            grid.addView(swatch, lp);
        }
        content.addView(grid);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setView(content)
                .setPositiveButton("确定", (d, w) -> {
                    int c = Style.parseColor(input.getText().toString(), initial);
                    callback.onColor(c);
                })
                .setNegativeButton("取消", null)
                .create();
        dialog.show();
    }

    private TextView label(String text) {
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextSize(14);
        return tv;
    }

    private LinearLayout row(String title, View control) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, (int) dp(4), 0, (int) dp(4));
        TextView tv = label(title);
        row.addView(tv, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(control, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f));
        return row;
    }

    private LinearLayout seekRow(String title, SeekBar seek, TextView value) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, (int) dp(2), 0, (int) dp(2));
        row.addView(label(title), new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(seek, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f));
        row.addView(value);
        return row;
    }

    private abstract static class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }

    private abstract static class SimpleItemSelected implements android.widget.AdapterView.OnItemSelectedListener {
        @Override
        public void onNothingSelected(android.widget.AdapterView<?> parent) {
        }

        @Override
        public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
            onItemSelected(position);
        }

        public abstract void onItemSelected(int position);
    }
}
