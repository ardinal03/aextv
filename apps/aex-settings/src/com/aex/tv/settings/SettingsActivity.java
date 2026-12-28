package com.aex.tv.settings;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * AEX Settings v1.1 — Hardened 2-pane modern TV Settings app
 * with live bilingual refresh (including sidebar subtitle) and D-pad focus preservation.
 */
public class SettingsActivity extends Activity {
    private static final int NAV_COUNT = 5;

    private int activeIndex = 0;
    private TextView sidebarSubtitle;
    private LinearLayout sidebarList;
    private LinearLayout contentPane;
    private ScrollView contentScroll;
    private final LinearLayout[] navItems = new LinearLayout[NAV_COUNT];
    private final ImageView[] navIcons = new ImageView[NAV_COUNT];
    private final TextView[] navLabels = new TextView[NAV_COUNT];

    private NetworkSection networkSection;
    private DisplaySection displaySection;
    private AppsSection appsSection;
    private SystemSection systemSection;
    private AboutSection aboutSection;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Runnable refreshCurrent = new Runnable() {
            @Override
            public void run() {
                renderActiveSection(false, true);
            }
        };
        Runnable onLangChanged = new Runnable() {
            @Override
            public void run() {
                rebuildSidebarLabels();
                renderActiveSection(false, true);
            }
        };

        networkSection = new NetworkSection(this, refreshCurrent);
        displaySection = new DisplaySection(this, refreshCurrent);
        appsSection = new AppsSection(this, refreshCurrent);
        systemSection = new SystemSection(this, refreshCurrent, onLangChanged);
        aboutSection = new AboutSection(this);

        setContentView(buildRootLayout());
        renderActiveSection(false, false);

        if (navItems[0] != null) {
            navItems[0].post(new Runnable() {
                @Override public void run() { navItems[0].requestFocus(); }
            });
        }
    }

    @Override
    public void onBackPressed() {
        View cur = getCurrentFocus();
        boolean inSidebar = false;
        for (View v : navItems) {
            if (v == cur) {
                inSidebar = true;
                break;
            }
        }
        if (!inSidebar && navItems[activeIndex] != null) {
            navItems[activeIndex].requestFocus();
            return;
        }
        super.onBackPressed();
    }

    private View buildRootLayout() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(SettingsTheme.backdropDrawable());

        LinearLayout split = new LinearLayout(this);
        split.setOrientation(LinearLayout.HORIZONTAL);

        // Left Sidebar (256dp)
        LinearLayout sidebar = new LinearLayout(this);
        sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setBackgroundColor(SettingsTheme.BG_SIDEBAR);
        int spH = SettingsTheme.dp(this, 22);
        int spV = SettingsTheme.dp(this, 30);
        sidebar.setPadding(spH, spV, spH, spV);

        // Brand Header: AEX [TV] / Settings
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);

        TextView aex = new TextView(this);
        aex.setText("AEX");
        aex.setTextColor(SettingsTheme.TEXT_PRIMARY);
        aex.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        aex.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        aex.setLetterSpacing(0.14f);
        brand.addView(aex);

        TextView tv = new TextView(this);
        tv.setText("TV");
        tv.setTextColor(SettingsTheme.BG_BASE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setBackground(SettingsTheme.brandBadge(this));
        tv.setPadding(SettingsTheme.dp(this, 6), SettingsTheme.dp(this, 2),
                SettingsTheme.dp(this, 6), SettingsTheme.dp(this, 2));
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvLp.leftMargin = SettingsTheme.dp(this, 7);
        brand.addView(tv, tvLp);

        sidebar.addView(brand);

        sidebarSubtitle = new TextView(this);
        sidebarSubtitle.setText(AexStrings.t("SETTINGS", "PENGATURAN"));
        sidebarSubtitle.setTextColor(SettingsTheme.TEXT_MUTED);
        sidebarSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        sidebarSubtitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        sidebarSubtitle.setLetterSpacing(0.16f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = SettingsTheme.dp(this, 6);
        subLp.bottomMargin = SettingsTheme.dp(this, 24);
        sidebar.addView(sidebarSubtitle, subLp);

        sidebarList = new LinearLayout(this);
        sidebarList.setOrientation(LinearLayout.VERTICAL);
        buildSidebarItems();
        sidebar.addView(sidebarList, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView foot = new TextView(this);
        foot.setText("AEX TV OS 1.0");
        foot.setTextColor(SettingsTheme.TEXT_MUTED);
        foot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        sidebar.addView(foot);

        split.addView(sidebar, new LinearLayout.LayoutParams(
                SettingsTheme.dp(this, 256), ViewGroup.LayoutParams.MATCH_PARENT));

        // Vertical hairline divider
        View vDiv = new View(this);
        vDiv.setBackgroundColor(SettingsTheme.BORDER_SUBTLE);
        split.addView(vDiv, new LinearLayout.LayoutParams(
                SettingsTheme.dp(this, 1), ViewGroup.LayoutParams.MATCH_PARENT));

        // Right Content Pane
        contentScroll = new ScrollView(this);
        contentScroll.setVerticalScrollBarEnabled(false);
        contentScroll.setClipChildren(false);
        contentScroll.setClipToPadding(false);

        contentPane = new LinearLayout(this);
        contentPane.setOrientation(LinearLayout.VERTICAL);
        contentPane.setClipChildren(false);
        contentPane.setClipToPadding(false);
        int cpH = SettingsTheme.dp(this, 40);
        int cpV = SettingsTheme.dp(this, 32);
        contentPane.setPadding(cpH, cpV, cpH, cpV);

        contentScroll.addView(contentPane, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        split.addView(contentScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        root.addView(split, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private String[] getNavTitles() {
        return new String[]{
                AexStrings.t("Network", "Jaringan"),
                AexStrings.t("Display", "Tampilan"),
                AexStrings.t("Apps", "Aplikasi"),
                AexStrings.t("System", "Sistem"),
                AexStrings.t("About", "Tentang")
        };
    }

    private void buildSidebarItems() {
        String[] titles = getNavTitles();
        sidebarList.removeAllViews();

        for (int i = 0; i < NAV_COUNT; i++) {
            final int idx = i;
            final LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setFocusable(true);
            item.setFocusableInTouchMode(false);
            item.setClickable(true);
            item.setPadding(SettingsTheme.dp(this, 14), SettingsTheme.dp(this, 12),
                    SettingsTheme.dp(this, 14), SettingsTheme.dp(this, 12));

            ImageView iv = new ImageView(this);
            int iconSz = SettingsTheme.dp(this, 20);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(iconSz, iconSz);
            ivLp.rightMargin = SettingsTheme.dp(this, 14);
            item.addView(iv, ivLp);

            TextView tv = new TextView(this);
            tv.setText(titles[i]);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            item.addView(tv);

            navItems[i] = item;
            navIcons[i] = iv;
            navLabels[i] = tv;

            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus && activeIndex != idx) {
                        activeIndex = idx;
                        renderActiveSection(false, false);
                    }
                    updateNavStyles();
                }
            });

            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activeIndex = idx;
                    renderActiveSection(true, false);
                    updateNavStyles();
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = SettingsTheme.dp(this, 6);
            sidebarList.addView(item, lp);
        }
        updateNavStyles();
    }

    private void rebuildSidebarLabels() {
        if (sidebarSubtitle != null) {
            sidebarSubtitle.setText(AexStrings.t("SETTINGS", "PENGATURAN"));
        }
        String[] titles = getNavTitles();
        for (int i = 0; i < NAV_COUNT; i++) {
            if (navLabels[i] != null) navLabels[i].setText(titles[i]);
        }
    }

    private void updateNavStyles() {
        for (int i = 0; i < NAV_COUNT; i++) {
            if (navItems[i] == null) continue;
            boolean focused = navItems[i].isFocused();
            boolean selected = (i == activeIndex);
            navItems[i].setBackground(SettingsTheme.navItemBg(this, selected, focused));
            int fg = focused ? SettingsTheme.TEXT_PRIMARY
                    : (selected ? SettingsTheme.ACCENT_CYAN : SettingsTheme.TEXT_SECONDARY);
            navIcons[i].setImageDrawable(SettingsTheme.navIcon(i, fg));
            navLabels[i].setTextColor(fg);
        }
    }

    private void renderActiveSection(boolean focusFirstChild, boolean preserveContentFocus) {
        if (isFinishing() || isDestroyed() || contentPane == null) return;

        int focusedChildIdx = -1;
        if (preserveContentFocus) {
            View curFocus = getCurrentFocus();
            if (curFocus != null) {
                for (int i = 0; i < contentPane.getChildCount(); i++) {
                    if (contentPane.getChildAt(i) == curFocus) {
                        focusedChildIdx = i;
                        break;
                    }
                }
            }
        }

        contentPane.removeAllViews();
        if (!preserveContentFocus) {
            contentScroll.scrollTo(0, 0);
        }

        if (activeIndex == 0) {
            networkSection.render(contentPane);
        } else if (activeIndex == 1) {
            displaySection.render(contentPane);
        } else if (activeIndex == 2) {
            appsSection.render(contentPane);
        } else if (activeIndex == 3) {
            systemSection.render(contentPane);
        } else {
            aboutSection.render(contentPane);
        }

        if (focusFirstChild) {
            focusFocusableAtOrAfter(0);
        } else if (focusedChildIdx >= 0) {
            if (!focusFocusableAtOrAfter(focusedChildIdx)) {
                focusFocusableAtOrAfter(0);
            }
        }
    }

    private boolean focusFocusableAtOrAfter(int startIdx) {
        for (int i = Math.min(startIdx, Math.max(0, contentPane.getChildCount() - 1));
             i < contentPane.getChildCount(); i++) {
            View child = contentPane.getChildAt(i);
            if (child != null && child.isFocusable()) {
                child.requestFocus();
                return true;
            }
        }
        return false;
    }
}
