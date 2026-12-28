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

import java.util.ArrayList;
import java.util.List;

/**
 * AEX Settings v2.0 — tvOS Floating Minimalist 2-Pane TV Shell.
 * Implements strict Locked Active Tab D-pad routing:
 * - Left from any right-pane row ALWAYS returns to the active sidebar tab.
 * - Up/Down edges are clamped cleanly to prevent erratic focus jumps.
 */
public class SettingsActivity extends Activity {
    private static final int NAV_COUNT = 5;
    private static final int NAV_ID_BASE = 0x7A0010;
    private static final int CONTENT_ID_BASE = 0x7A1000;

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
        AexStrings.refresh();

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
        appsSection = new AppsSection(this, refreshCurrent, new Runnable() {
            @Override public void run() { wireContentFocusLocks(); }
        });
        systemSection = new SystemSection(this, refreshCurrent, onLangChanged);
        aboutSection = new AboutSection(this, refreshCurrent);

        setContentView(buildRootLayout());
        renderActiveSection(false, false);

        if (navItems[0] != null) {
            navItems[0].post(new Runnable() {
                @Override public void run() { navItems[0].requestFocus(); }
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        AexStrings.refresh();
        rebuildSidebarLabels();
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

        // Left Sidebar (248dp)
        LinearLayout sidebar = new LinearLayout(this);
        sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setBackgroundColor(SettingsTheme.BG_SIDEBAR);
        int spH = SettingsTheme.dp(this, 22);
        int spV = SettingsTheme.dp(this, 30);
        sidebar.setPadding(spH, spV, spH, spV);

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
        subLp.bottomMargin = SettingsTheme.dp(this, 26);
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
                SettingsTheme.dp(this, 248), ViewGroup.LayoutParams.MATCH_PARENT));

        View vDiv = new View(this);
        vDiv.setBackgroundColor(SettingsTheme.DIVIDER);
        split.addView(vDiv, new LinearLayout.LayoutParams(
                Math.max(1, SettingsTheme.dp(this, 1)), ViewGroup.LayoutParams.MATCH_PARENT));

        // Right Content Pane
        contentScroll = new ScrollView(this);
        contentScroll.setVerticalScrollBarEnabled(false);
        contentScroll.setClipChildren(false);
        contentScroll.setClipToPadding(false);

        contentPane = new LinearLayout(this);
        contentPane.setOrientation(LinearLayout.VERTICAL);
        contentPane.setClipChildren(false);
        contentPane.setClipToPadding(false);
        int cpH = SettingsTheme.dp(this, 36);
        int cpV = SettingsTheme.dp(this, 30);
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
            item.setId(NAV_ID_BASE + i);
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

            // Clamp vertical navigation inside sidebar cleanly
            item.setNextFocusLeftId(NAV_ID_BASE + i);
            item.setNextFocusUpId(NAV_ID_BASE + Math.max(0, i - 1));
            item.setNextFocusDownId(NAV_ID_BASE + Math.min(NAV_COUNT - 1, i + 1));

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

        int focusedFocusableRank = -1;
        if (preserveContentFocus) {
            View curFocus = getCurrentFocus();
            if (curFocus != null) {
                List<View> oldFocusables = collectFocusableRows(contentPane);
                for (int i = 0; i < oldFocusables.size(); i++) {
                    if (oldFocusables.get(i) == curFocus) {
                        focusedFocusableRank = i;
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

        List<View> newFocusables = wireContentFocusLocks();

        if (focusFirstChild && !newFocusables.isEmpty()) {
            newFocusables.get(0).requestFocus();
        } else if (focusedFocusableRank >= 0 && !newFocusables.isEmpty()) {
            int targetIdx = Math.min(focusedFocusableRank, newFocusables.size() - 1);
            newFocusables.get(targetIdx).requestFocus();
        }
    }

    /** Explicitly lock D-pad Left -> active sidebar tab and Up/Down chain inside contentPane. */
    private List<View> wireContentFocusLocks() {
        List<View> rows = collectFocusableRows(contentPane);
        int activeNavId = NAV_ID_BASE + activeIndex;

        for (int i = 0; i < rows.size(); i++) {
            View v = rows.get(i);
            int id = CONTENT_ID_BASE + i;
            v.setId(id);
            v.setNextFocusLeftId(activeNavId);
            v.setNextFocusRightId(id);
            v.setNextFocusUpId(i == 0 ? id : (CONTENT_ID_BASE + i - 1));
            v.setNextFocusDownId(i == rows.size() - 1 ? id : (CONTENT_ID_BASE + i + 1));
        }

        int firstRightId = rows.isEmpty() ? activeNavId : CONTENT_ID_BASE;
        for (int i = 0; i < NAV_COUNT; i++) {
            if (navItems[i] != null) {
                navItems[i].setNextFocusRightId(i == activeIndex ? firstRightId : (NAV_ID_BASE + i));
            }
        }
        return rows;
    }

    private static List<View> collectFocusableRows(ViewGroup parent) {
        List<View> out = new ArrayList<View>();
        if (parent == null) return out;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            if (child.isFocusable()) {
                out.add(child);
            } else if (child instanceof ViewGroup) {
                out.addAll(collectFocusableRows((ViewGroup) child));
            }
        }
        return out;
    }
}
