package com.dsh.folderstyle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQ_IMAGE = 4001;
    private static final String[] CATEGORY_NAMES = {
            "小文件夹",
            "大文件夹 · 九宫格",
            "大文件夹 · 四宫格",
            "大文件夹 · 突出首应用",
            "大文件夹 · 3×1 长条",
            "大文件夹 · 1×3 长条",
            "大文件夹 · 其他/兜底",
            "应用卡片",
            "底部 Dock 栏",
            "桌面小组件（实验性）"
    };
    private static final int[] CATEGORIES = {
            Config.CAT_SMALL,
            Config.CAT_BIG_NINE,
            Config.CAT_BIG_FOUR,
            Config.CAT_BIG_HIGHLIGHT,
            Config.CAT_BIG_3X1,
            Config.CAT_BIG_1X3,
            Config.CAT_BIG_DEFAULT,
            Config.CAT_CARD,
            Config.CAT_DOCK,
            Config.CAT_WIDGET
    };

    private Config config;
    private int currentCategory = 0;
    private Spinner categorySpinner;
    private StyleEditorView editor;
    private PreviewView preview;
    private TextView status;
    private TextView hookStatusView;
    private boolean updating;
    private boolean pendingSave;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable saveRunnable = this::saveNow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = SettingsStore.load(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(14), dp(18), dp(28));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("FuFolder");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView intro = new TextView(this);
        intro.setTextSize(13);
        intro.setText("FuFolder：自定义 ColorOS 系统桌面的小文件夹、三种大文件夹、应用卡片和底部 Dock 栏背景。\n"
                + "在 LSPosed 中启用本模块并勾选「系统桌面」，右上角菜单可重启桌面。修改会自动保存并刷新。");
        intro.setPadding(0, dp(6), 0, dp(10));
        root.addView(intro);

        categorySpinner = new Spinner(this);
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, CATEGORY_NAMES);
        catAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(catAdapter);
        root.addView(categorySpinner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        preview = new PreviewView(this);
        root.addView(preview, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        editor = new StyleEditorView(this, this::onStyleChanged, CATEGORIES[0]);
        root.addView(editor, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        Button copyButton = new Button(this);
        copyButton.setAllCaps(false);
        copyButton.setText("复制到全部大文件夹");
        copyButton.setOnClickListener(v -> copyToAllBigFolders());
        actions.addView(copyButton, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button resetButton = new Button(this);
        resetButton.setAllCaps(false);
        resetButton.setText("恢复系统默认");
        resetButton.setOnClickListener(v -> resetCurrent());
        actions.addView(resetButton, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(actions);

        status = new TextView(this);
        status.setTextSize(12);
        status.setText("提示：复制按钮会把当前样式同步到 6 个“大文件夹”分类。");
        status.setPadding(0, dp(8), 0, 0);
        root.addView(status);

        TextView hookTitle = new TextView(this);
        hookTitle.setText("模块连接状态");
        hookTitle.setTextSize(14);
        hookTitle.setTypeface(Typeface.DEFAULT_BOLD);
        hookTitle.setPadding(0, dp(16), 0, dp(2));
        root.addView(hookTitle);

        hookStatusView = new TextView(this);
        hookStatusView.setTextSize(12);
        hookStatusView.setPadding(0, 0, 0, 0);
        root.addView(hookStatusView);

        Button refreshStatus = new Button(this);
        refreshStatus.setAllCaps(false);
        refreshStatus.setText("刷新连接状态");
        refreshStatus.setOnClickListener(v -> updateHookStatus());
        root.addView(refreshStatus, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(scroll);

        updating = true;
        categorySpinner.setSelection(0, false);
        updating = false;
        loadCategory(0);
        categorySpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (updating) return;
                flushSave();
                loadCategory(position);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateHookStatus();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_restart_launcher) {
            confirmRestartLauncher();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void confirmRestartLauncher() {
        new AlertDialog.Builder(this)
                .setTitle("重启系统桌面")
                .setMessage("会结束系统桌面进程并让系统重新启动它，约 1-2 秒。已保存的样式不受影响。")
                .setPositiveButton("重启", (dialog, which) -> requestRestartLauncher())
                .setNegativeButton("取消", null)
                .show();
    }

    private void requestRestartLauncher() {
        long token = SettingsStore.bumpRestartToken(this);
        try {
            getContentResolver().notifyChange(ConfigManager.CONFIG_URI, null);
        } catch (Throwable ignored) {
        }
        String msg = token > 0
                ? "已发送重启请求；如果桌面没有重启，请确认 LSPosed 已启用本模块并勾选系统桌面"
                : "重启请求失败";
        status.setText(msg);
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void loadCategory(int position) {
        currentCategory = position;
        Style s = config.get(CATEGORIES[position]);
        editor.setStyle(s);
        preview.setPreview(s, CATEGORIES[position]);
        status.setText("提示：当前编辑「" + CATEGORY_NAMES[position] + "」。");
    }

    private void onStyleChanged(Style style) {
        if (updating) return;
        config.set(CATEGORIES[currentCategory], style);
        preview.setPreview(style, CATEGORIES[currentCategory]);
        pendingSave = true;
        handler.removeCallbacks(saveRunnable);
        handler.postDelayed(saveRunnable, 180);
    }

    private void flushSave() {
        handler.removeCallbacks(saveRunnable);
        if (pendingSave) saveNow();
    }

    private void saveNow() {
        pendingSave = false;
        config.set(CATEGORIES[currentCategory], editor.getStyle());
        SettingsStore.save(this, config);
        try {
            getContentResolver().notifyChange(ConfigManager.CONFIG_URI, null);
        } catch (Throwable ignored) {
        }
        status.setText("已保存，正在通知桌面刷新。");
    }

    private void copyToAllBigFolders() {
        Style src = editor.getStyle().copy();
        for (int cat : new int[]{Config.CAT_BIG_NINE, Config.CAT_BIG_FOUR,
                Config.CAT_BIG_HIGHLIGHT, Config.CAT_BIG_3X1, Config.CAT_BIG_1X3,
                Config.CAT_BIG_DEFAULT}) {
            config.set(cat, src.copy());
        }
        pendingSave = false;
        SettingsStore.save(this, config);
        try {
            getContentResolver().notifyChange(ConfigManager.CONFIG_URI, null);
        } catch (Throwable ignored) {
        }
        status.setText("已把当前样式复制到 6 个大文件夹分类。");
        Toast.makeText(this, "已复制", Toast.LENGTH_SHORT).show();
    }

    private void resetCurrent() {
        Style s = new Style();
        config.set(CATEGORIES[currentCategory], s);
        editor.setStyle(s);
        preview.setPreview(s, CATEGORIES[currentCategory]);
        pendingSave = false;
        SettingsStore.save(this, config);
        try {
            getContentResolver().notifyChange(ConfigManager.CONFIG_URI, null);
        } catch (Throwable ignored) {
        }
        status.setText("已恢复「" + CATEGORY_NAMES[currentCategory] + "」为系统默认。");
    }

    public void pickImage() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, REQ_IMAGE);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开图片选择器", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateHookStatus() {
        if (hookStatusView == null) return;
        String[][] rows = {
                {"config", "配置通道"},
                {"small", "小文件夹 draw Hook"},
                {"big_flat", "大文件夹 draw Hook（静态）"},
                {"big_anim", "大文件夹 draw Hook（动画）"},
                {"preview_setbg_run", "小文件夹 setBackground 运行"},
                {"big_setbg_run", "大文件夹 setBackground 运行"},
                {"bgview_small", "小文件夹背景视图"},
                {"bgview_big", "大文件夹背景视图"},
                {"card", "应用卡片 Hook"},
                {"card_container", "卡片容器 Hook"},
                {"dock", "底部 Dock 背景"},
                {"widget", "桌面小组件 Hook"}
        };
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
        StringBuilder sb = new StringBuilder();
        for (String[] row : rows) {
            long t = SettingsStore.hookTime(this, row[0]);
            if (sb.length() > 0) sb.append('\n');
            sb.append(t > 0 ? "✓ " : "— ").append(row[1]);
            if (t > 0) sb.append("：").append(fmt.format(new Date(t)));
        }
        sb.append("\n\n安装诊断（✓ 成功 / ✗ 失败 / — 未上报）：");
        String[][] installRows = {
                {"inst_preview_class", "小文件夹类 OplusPreviewBackground"},
                {"inst_preview_draw", "旧 drawBackground 挂钩"},
                {"inst_base_draw", "旧基类 drawBackground 挂钩"},
                {"inst_preview_setbg", "小文件夹 setBackground 挂钩"},
                {"inst_foldericon_class", "FolderIcon 类"},
                {"inst_bigicon_class", "旧 BigFolderIcon 类"},
                {"inst_flexibleicon_class", "FlexibleFolderIcon 类"},
                {"inst_big_class", "旧版 BigFolderBackground"},
                {"inst_big_draw", "旧版大文件夹 drawBackground"},
                {"inst_big_setbg", "旧版大文件夹 setBackground"},
                {"inst_bgview_class", "FolderRoundImageView 类"},
                {"inst_bgview_draw", "FolderRoundImageView onDraw 挂钩"},
                {"inst_dock_hotseat", "Dock Hotseat 类"},
                {"inst_dock_hook", "Dock 背景 Hook"}
        };
        for (String[] row : installRows) {
            sb.append('\n').append(pairState(row[0])).append(' ').append(row[1]);
        }
        sb.append("\n（打开桌面并切回本 App 后刷新；draw Hook 与背景视图 Hook 通常只需其中一条。）");
        hookStatusView.setText(sb.toString());
    }

    private String pairState(String base) {
        long ok = SettingsStore.hookTime(this, base + "_ok");
        long fail = SettingsStore.hookTime(this, base + "_fail");
        if (ok == 0 && fail == 0) return "—";
        return ok >= fail ? "✓" : "✗";
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_IMAGE || resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        String name = ImageStore.save(this, uri);
        if (name.isEmpty()) {
            Toast.makeText(this, "图片保存失败", Toast.LENGTH_SHORT).show();
            return;
        }
        String displayName = null;
        try (Cursor c = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) displayName = c.getString(0);
        } catch (Throwable ignored) {
        }
        boolean ninePatchHint = displayName != null
                && displayName.toLowerCase(Locale.ROOT).endsWith(".9.png");
        editor.setImage(name, ninePatchHint);
        preview.onImageChanged();
    }

    @Override
    protected void onPause() {
        super.onPause();
        flushSave();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(saveRunnable);
        super.onDestroy();
    }
}
