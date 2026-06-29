package com.laksakanda.ownerdashboard;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import org.json.*;

import android.annotation.SuppressLint;

import com.google.firebase.FirebaseApp;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.WriteBatch;

import java.io.*;
import java.text.*;
import java.util.*;

public class MainActivity extends Activity {
    private final int C_BG = Color.rgb(3, 9, 20);
    private final int C_PANEL_DARK = Color.rgb(2, 8, 20);
    private final int C_CYAN = Color.rgb(0, 217, 255);
    private final int C_GREEN = Color.rgb(28, 255, 139);
    private final int C_PURPLE = Color.rgb(166, 107, 255);
    private final int C_GOLD = Color.rgb(255, 191, 51);
    private final int C_RED = Color.rgb(195, 21, 34);
    private final int C_TEXT = Color.rgb(234, 247, 255);
    private final int C_MUTED = Color.rgb(127, 163, 195);

    private FrameLayout root;
    private LinearLayout content;
    private LinearLayout bottomNav;
    private String currentPage = "home";
    private final ArrayList<RouteLive> liveRoutes = new ArrayList<>();
    private final ArrayList<String> liveUpdateLines = new ArrayList<>();
    private final HashMap<String, Long> liveUpdateScoreMap = new HashMap<>();
    private final ArrayList<RouteQR> registeredQR = new ArrayList<>();
    private final ArrayList<RouteCompare> compareRoutes = new ArrayList<>();
    private final ArrayList<CustomerChartPoint> customerChartPoints = new ArrayList<>();
    private final ArrayList<CustomerChartPoint> oldCustomerChartPoints = new ArrayList<>();
    private final ArrayList<RouteCompare> oldCompareRoutes = new ArrayList<>();
    private final ArrayList<RecordBackupItem> todayRecordItems = new ArrayList<>();
    private final HashMap<String, ArrayList<RecordBackupItem>> firestoreRecordBackupMap = new HashMap<>();
    private EditText oldFromInput, oldToInput, oldRouteInput;
    private LinearLayout oldDataList;
    private final ArrayList<RecordBackupItem> oldDetailsRecords = new ArrayList<>();
    private int oldDetailsPage = 0;
    private Runnable routeDataBackupRunnable;
    private Runnable midnightBackupRunnable;
    private String activeRouteDataDate;
    private final HashMap<String, ArrayList<CustomerChartPoint>> firestoreCustomerPointMap = new HashMap<>();
    private final HashMap<String, Long> firestoreRouteScoreMap = new HashMap<>();
    private boolean firebaseReadConnected = false;
    private boolean localBackupConnected = false;
    private boolean googleDriveConnected = false;
    private Uri backupFolderUri;
    private Bitmap latestQrBitmap;
    private RouteQR latestQr;
    private FirebaseAuth firebaseAuth;
    private GoogleSignInClient googleSignInClient;
    private TextView authStatusText;
    private LinearLayout allowedUsersList;
    private LinearLayout newCustomerRequestList;
    private LinearLayout routeCustomerList;
    private EditText routeCustomerSearchInput;
    private int newCustomerPendingCount = 0;
    private int routeCustomerPage = 0;
    private String routeCustomerSelectedRoute = "";

    private TextView routeCountText, todayTotalText, lastWeightText, lastRouteText, registeredCountText, backupLocationText;
    private TextView liveUpdateLine1, liveUpdateLine2;
    private EditText routeNoInput, routeNameInput, collectorInput;
    private ImageView qrImageView;
    private TextView qrRouteText, qrNameText, qrCollectorText;
    private LinearLayout qrPreviewBox, registeredList;
    private Handler handler = new Handler(Looper.getMainLooper());
    private String lastSearchPopup = "";
    private TextView printerStatusText;
    private TextView liveStateText;
    private boolean printerConnected = false;
    private boolean printerBlinkOn = true;
    private volatile boolean qrPrintInProgress = false;
    private boolean routeNumberKeypadShowing = false;
    private String selectedPrinterAddress;
    private String selectedPrinterName;
    private final Handler printerHandler = new Handler(Looper.getMainLooper());

    private ListenerRegistration firestoreDaysListener;
    private final ArrayList<ListenerRegistration> firestoreDirectListeners = new ArrayList<>();
    private final HashMap<String, RouteLive> firestoreRouteMap = new HashMap<>();
    private final HashMap<String, LatestRecord> latestRecordCache = new HashMap<>();
    private final HashMap<String, ListenerRegistration> firestoreRecordListeners = new HashMap<>();
    private final HashMap<String, String> routeNameCache = new HashMap<>();
    private final HashMap<String, String> collectorNameCache = new HashMap<>();
    private static final int MAX_ROUTE_NUMBER_TO_READ = 999;
    private ListenerRegistration newCustomerRequestsListener;
    private ListenerRegistration registeredRoutesSyncListener;

    private static final int REQ_BACKUP_FOLDER = 501;
    private static final int REQ_RESTORE_FILE = 502;
    private static final int REQ_BT = 503;
    private static final int REQ_IMPORT_TEXT = 504;
    private static final int REQ_IMPORT_CUSTOMERS = 505;
    private static final int REQ_GOOGLE_SIGN_IN = 506;
    private static final int REQ_EXPORT_QR_PDF = 507;
    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final String AUTO_OWNER_EMAIL = "laksakanda.owner@gmail.com";
    private static final String AUTO_OWNER_PASSWORD = "laksakanda19900217Owner#";

    // Firestore configuration for Route app data.
    // Route app data path example:
    // Exact route app records path:
    // factories/laksakanda/routeCollections/{routeId}/days/{date}/records/{autoId}
    private static final String FIRESTORE_FACTORIES = "factories";
    private static final String FIRESTORE_FACTORY_ID = "laksakanda";
    private static final String FIRESTORE_ROUTE_COLLECTION = "routeCollections";
    private static final int REQUEST_BLUETOOTH_PERMISSION = 500;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(C_BG);
        getWindow().setNavigationBarColor(C_BG);
        getWindow().getDecorView().setBackgroundColor(C_BG);
        loadRegisteredQR();
        loadPrinterSettings();
        buildRoot();
        setupFirebaseAuth();
        attemptOwnerAutoEmailLogin();
        showHome();
        startFirebaseRouteSync();
        listenNewCustomerRequestsCount();
        startPrinterStatusMonitor();
        scheduleMidnightRouteDataBackup();
    }

    private void buildRoot() {
        root = new FrameLayout(this);
        root.setBackground(new FuturisticBackgroundDrawable());
        setContentView(root);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(12), dp(8), dp(12), dp(74));
        root.addView(shell, new FrameLayout.LayoutParams(-1, -1));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        shell.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        bottomNav = new LinearLayout(this);
        bottomNav.setOrientation(LinearLayout.HORIZONTAL);
        bottomNav.setPadding(dp(5), dp(5), dp(5), dp(5));
        bottomNav.setGravity(Gravity.CENTER);
        bottomNav.setBackground(panelBg(dp(18), Color.argb(235, 5, 18, 38), Color.argb(240, 1, 7, 18), C_CYAN));
        raise(bottomNav, 12);
        FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(-1, dp(64), Gravity.BOTTOM);
        navLp.setMargins(dp(8), 0, dp(8), dp(6));
        root.addView(bottomNav, navLp);
        renderNav();
    }

    private void addHeaderLogo(LinearLayout parent) {
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER);
        brand.setPadding(dp(14), dp(12), dp(14), dp(14));
        brand.setBackground(panelBg(dp(18), Color.argb(235, 5, 22, 46), Color.argb(248, 2, 9, 22), C_CYAN));
        raise(brand, 10);
        parent.addView(brand, lp(-1, -2, 0, 0, 0, dp(12)));

        ImageView logo = new ImageView(this);
        logo.setImageResource(getResources().getIdentifier("vinds_logo_blue_clean_no_border", "drawable", getPackageName()));
        logo.setAdjustViewBounds(true);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        brand.addView(logo, new LinearLayout.LayoutParams(dp(238), dp(104)));

        TextView name = tv("LAKSAKANDA TEA FACTORY", 19, true, C_TEXT);
        name.setGravity(Gravity.CENTER);
        name.setLetterSpacing(0.06f);
        name.setShadowLayer(dp(8), 0, 0, C_CYAN);
        brand.addView(name, lp(-1, -2, 0, 0, 0, dp(2)));

        TextView sub = tv("Owner live route monitoring system", 11, true, Color.rgb(139, 200, 231));
        sub.setGravity(Gravity.CENTER);
        brand.addView(sub);

        LinearLayout status = new LinearLayout(this);
        status.setGravity(Gravity.CENTER);
        status.setOrientation(LinearLayout.HORIZONTAL);
        liveStateText = tv("● LIVE STATE CHECKING      ", 11, true, C_GOLD);
        liveStateText.setShadowLayer(dp(5), 0, 0, C_GOLD);
        status.addView(liveStateText);
        updateLiveStateText();

        printerStatusText = tv("● PRINTER DISCONNECTED", 11, true, C_RED);
        printerStatusText.setShadowLayer(dp(6), 0, 0, C_RED);
        status.addView(printerStatusText);
        updatePrinterStatusText();
        parent.addView(status, lp(-1, -2, 0, 0, 0, dp(14)));
    }

    private ScrollView pageScroll() {
        content.removeAllViews();
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(false);
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        sv.addView(inner, new ScrollView.LayoutParams(-1, -2));
        content.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        addHeaderLogo(inner);
        return sv;
    }

    private LinearLayout scrollInner(ScrollView sv) { return (LinearLayout) sv.getChildAt(0); }

    private void showHome() {
        currentPage = "home";
        renderNav();
        LinearLayout inner = scrollInner(pageScroll());
        addSummary(inner);
        addLiveUpdateFeedBox(inner);
        addSectionHeader(inner, "ROUTES", "View All ❯");
        addRouteSearch(inner);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        inner.addView(grid, lp(-1, -2));
        if (liveRoutes.isEmpty()) {
            TextView empty = tv("Today route data not found", 14, true, C_MUTED);
            empty.setGravity(Gravity.CENTER);
            inner.addView(empty, lp(-1, -2, 0, dp(16), 0, dp(16)));
        }
        for (int i = 0; i < Math.min(liveRoutes.size(), 10); i++) addRouteCard(grid, liveRoutes.get(i), i == 0);
    }

    private void addSummary(LinearLayout parent) {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        parent.addView(grid, lp(-1, -2, 0, 0, 0, dp(18)));
        routeCountText = addSummaryCard(grid, "⌘", "Connected\nRoutes", liveRoutes.size() + "/" + Math.max(registeredQR.size(), liveRoutes.size()), "Live", C_CYAN);
        todayTotalText = addSummaryCard(grid, "♧", "Today\nTotal", fmtNum(totalCompare()), "kg", C_GREEN);
        RouteLive summaryLatest = getLatestRouteByScore();
        String lastWeight = summaryLatest == null ? "0" : String.valueOf(summaryLatest.last);
        String liveRoute = summaryLatest == null ? "-" : "R" + summaryLatest.route;
        String liveCustomer = "-";
        if (summaryLatest != null) {
            LatestRecord lr = latestRecordCache.get(summaryLatest.route);
            if (lr != null) {
                String no = lr.customerNo == null ? "" : lr.customerNo.trim();
                String name = lr.customerName == null ? "" : lr.customerName.trim();
                if (!no.isEmpty() && !name.isEmpty()) liveCustomer = no + " - " + name;
                else if (!no.isEmpty()) liveCustomer = no;
                else if (!name.isEmpty()) liveCustomer = name;
            }
            if ("-".equals(liveCustomer)) liveCustomer = summaryLatest.customer;
        }
        lastWeightText = addSummaryCard(grid, "▣", "Last\nWeight", lastWeight, "kg", C_PURPLE);
        lastRouteText = addSummaryCard(grid, "⌖", "Live\nCustomer", liveRoute, liveCustomer, C_GOLD);
    }

    private RouteLive getLatestRoute() {
        return getLatestRouteByScore();
    }

    private RouteLive getLatestRouteByScore() {
        if (liveRoutes.isEmpty()) return null;
        RouteLive latest = liveRoutes.get(0);
        long best = firestoreRouteScoreMap.containsKey(latest.route) ? firestoreRouteScoreMap.get(latest.route) : Long.MIN_VALUE;
        for (RouteLive r : liveRoutes) {
            long score = firestoreRouteScoreMap.containsKey(r.route) ? firestoreRouteScoreMap.get(r.route) : Long.MIN_VALUE;
            if (score > best) {
                best = score;
                latest = r;
            }
        }
        return latest;
    }

    private TextView addSummaryCard(GridLayout grid, String icon, String label, String value, String small, int color) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(5), dp(8), dp(5), dp(8));
        card.setBackground(embossBg(dp(16), color));
        raise(card, 8);
        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = 0;
        glp.height = dp(116);
        glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        glp.setMargins(dp(5), dp(5), dp(5), dp(7));
        grid.addView(card, glp);

        TextView ic = tv(icon, 23, true, color);
        ic.setGravity(Gravity.CENTER);
        ic.setShadowLayer(dp(8), 0, 0, color);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Color.argb(20, Color.red(color), Color.green(color), Color.blue(color)));
        ring.setStroke(dp(1), color);
        ic.setBackground(ring);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(42), dp(42));
        card.addView(ic, ilp);

        TextView lab = tv(label, 10, true, Color.rgb(185, 211, 233));
        lab.setGravity(Gravity.CENTER);
        card.addView(lab, lp(-1, -2, 0, dp(5), 0, 0));

        TextView val = tv(value, 24, true, color);
        val.setGravity(Gravity.CENTER);
        val.setShadowLayer(dp(8), 0, 0, color);
        card.addView(val, lp(-1, -2));

        TextView sm = tv(small, 11, true, color);
        sm.setGravity(Gravity.CENTER);
        card.addView(sm, lp(-1, -2, 0, dp(4), 0, 0));
        return val;
    }


    private void addLiveUpdateFeedBox(LinearLayout parent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(10));
        box.setBackground(panelBg(dp(16), Color.argb(232, 5, 22, 46), Color.argb(248, 2, 8, 20), C_GREEN));
        raise(box, 9);
        parent.addView(box, lp(-1, dp(104), dp(5), 0, dp(5), dp(16)));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);
        box.addView(top, lp(-1, -2, 0, 0, 0, dp(6)));

        TextView title = tv("LIVE CUSTOMER UPDATE", 12, true, C_GREEN);
        title.setLetterSpacing(0.06f);
        title.setShadowLayer(dp(7), 0, 0, C_GREEN);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        TextView right = tv("ROUTE • CUSTOMER", 10, true, Color.rgb(185, 223, 242));
        right.setGravity(Gravity.RIGHT);
        top.addView(right);

        liveUpdateLine1 = tv("", 14, true, C_TEXT);
        liveUpdateLine1.setSingleLine(false);
        liveUpdateLine1.setMaxLines(2);
        liveUpdateLine1.setEllipsize(TextUtils.TruncateAt.END);
        liveUpdateLine1.setLineSpacing(0, 1.12f);
        liveUpdateLine1.setPadding(dp(12), dp(5), dp(12), dp(5));
        liveUpdateLine1.setGravity(Gravity.CENTER_VERTICAL);
        liveUpdateLine1.setBackground(outlineBg(dp(10), Color.argb(60, 0, 217, 255), C_CYAN));
        box.addView(liveUpdateLine1, lp(-1, dp(58), 0, 0, 0, 0));
        liveUpdateLine2 = null;

        renderLiveUpdateFeedLines();
    }

    private void addLiveUpdateLine(String routeNo, String customerNo, String customerName, long score) {
        String route = formatRouteNo(routeNo == null ? "" : routeNo);
        if (route.trim().isEmpty() || route.equals("0")) route = routeNo == null ? "-" : routeNo;
        String name = customerName == null ? "" : customerName.trim();
        String no = customerNo == null ? "" : customerNo.trim();
        String customer;
        if (!no.isEmpty() && !name.isEmpty()) customer = no + " - " + name;
        else if (!name.isEmpty()) customer = name;
        else if (!no.isEmpty()) customer = no;
        else customer = "Customer";

        Long oldScore = liveUpdateScoreMap.get(route);
        if (oldScore != null && oldScore == score) return;
        liveUpdateScoreMap.put(route, score);

        String line = "Route " + route + "  •  " + customer;
        liveUpdateLines.remove(line);
        liveUpdateLines.add(0, line);
        while (liveUpdateLines.size() > 20) liveUpdateLines.remove(liveUpdateLines.size() - 1);
        runOnUiThread(this::renderLiveUpdateFeedLines);
    }

    private void renderLiveUpdateFeedLines() {
        if (liveUpdateLine1 == null) return;
        String l1 = liveUpdateLines.size() > 0 ? liveUpdateLines.get(0) : "Waiting for today live records...";
        String l2 = liveUpdateLines.size() > 1 ? liveUpdateLines.get(1) : "";
        liveUpdateLine1.setText(l2.trim().isEmpty() ? l1 : (l1 + "\n" + l2));
    }

    private void addSectionHeader(LinearLayout parent, String title, String right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row, lp(-1, -2, dp(2), dp(2), dp(2), dp(10)));
        TextView t = tv(title, 18, true, C_CYAN);
        t.setLetterSpacing(0.08f);
        t.setShadowLayer(dp(8), 0, 0, C_CYAN);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView r = tv(right, 12, true, Color.rgb(40, 244, 255));
        row.addView(r);
    }


    private void addRouteSearch(LinearLayout parent) {
        EditText search = new EditText(this);
        search.setHint("Route number type කරන්න");
        search.setHintTextColor(Color.rgb(95, 145, 170));
        search.setTextColor(C_TEXT);
        search.setTextSize(14);
        search.setSingleLine(true);
        search.setFocusable(false);
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setBackground(panelBg(dp(14), Color.argb(230, 8, 24, 48), Color.argb(245, 2, 8, 20), C_CYAN));
        raise(search, 7);
        parent.addView(search, lp(-1, dp(50), dp(2), 0, dp(2), dp(12)));
        search.setOnClickListener(v -> showRouteNumberLookupDialog());
    }

    private void showRouteNumberLookupDialog() {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(panelBg(dp(22), Color.argb(248, 7, 22, 45), Color.argb(252, 2, 8, 20), C_CYAN));
        d.setContentView(box);

        TextView title = tv("Route Number Search", 21, true, C_CYAN);
        title.setGravity(Gravity.CENTER);
        title.setShadowLayer(dp(8),0,0,C_CYAN);
        box.addView(title, lp(-1, -2, 0, 0, 0, dp(10)));

        TextView input = tv("", 28, true, C_TEXT);
        input.setGravity(Gravity.CENTER);
        input.setPadding(dp(8), dp(10), dp(8), dp(10));
        input.setBackground(outlineBg(dp(15), Color.argb(22,0,217,255), C_CYAN));
        box.addView(input, lp(-1, dp(64), 0, 0, 0, dp(8)));

        TextView routeName = tv("Route number එක type කරන්න", 13, true, C_GOLD);
        routeName.setGravity(Gravity.CENTER);
        box.addView(routeName, lp(-1, -2, 0, 0, 0, dp(12)));

        final StringBuilder typed = new StringBuilder();
        Runnable updatePreview = () -> {
            input.setText(typed.length() == 0 ? "" : typed.toString());
            String rn = typed.toString();
            String name = lookupRouteName(rn);
            routeName.setText(rn.isEmpty() ? "Route number එක type කරන්න" : (name == null || name.trim().isEmpty() ? "Route " + rn : rn + " - " + name));
        };

        GridLayout keys = new GridLayout(this);
        keys.setColumnCount(3);
        box.addView(keys, lp(-1, -2));
        String[] labs = {"1","2","3","4","5","6","7","8","9","⌫","0","ENTER"};
        for (String lab : labs) {
            TextView k = tv(lab, lab.equals("ENTER") ? 14 : 22, true, lab.equals("ENTER") ? C_GREEN : C_TEXT);
            k.setGravity(Gravity.CENTER);
            k.setBackground(panelBg(dp(14), Color.argb(235, 9, 32, 58), Color.argb(245, 2, 8, 20), lab.equals("ENTER") ? C_GREEN : C_CYAN));
            raise(k, 5);
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
            gp.width = 0; gp.height = dp(58); gp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f); gp.setMargins(dp(4), dp(4), dp(4), dp(4));
            keys.addView(k, gp);
            k.setOnClickListener(v -> {
                String t = ((TextView)v).getText().toString();
                if ("⌫".equals(t)) { if (typed.length() > 0) typed.deleteCharAt(typed.length()-1); updatePreview.run(); return; }
                if ("ENTER".equals(t)) {
                    RouteLive r = findRouteLive(typed.toString());
                    if (r == null) { toast("Route data නැහැ: " + typed); return; }
                    d.dismiss();
                    showRouteDialog(r);
                    return;
                }
                if (typed.length() < 4) typed.append(t);
                updatePreview.run();
            });
        }

        d.show();
        Window win = d.getWindow(); if (win != null) { win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .92), -2); }
    }

    private RouteLive findRouteLive(String routeNo) {
        String q = normalizeRouteNo(routeNo);
        for (RouteLive r : liveRoutes) if (normalizeRouteNo(r.route).equals(q)) return r;
        return null;
    }

    private String lookupRouteName(String routeNo) {
        String q = normalizeRouteNo(routeNo);
        if (q.isEmpty()) return "";
        for (RouteLive r : liveRoutes) if (normalizeRouteNo(r.route).equals(q)) return r.routeName;
        for (RouteQR r : registeredQR) if (normalizeRouteNo(r.routeNo).equals(q)) return r.routeName;
        return routeNameCache.get(q);
    }


    private void addEmptyDataMessage(LinearLayout parent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(16), dp(18), dp(16), dp(18));
        box.setBackground(panelBg(dp(18), Color.argb(225, 7, 22, 45), Color.argb(242, 2, 8, 20), C_CYAN));
        raise(box, 8);
        parent.addView(box, lp(-1, -2, dp(2), dp(4), dp(2), dp(12)));

        TextView title = tv("Today Firestore data not found", 16, true, C_CYAN);
        title.setGravity(Gravity.CENTER);
        title.setShadowLayer(dp(7), 0, 0, C_CYAN);
        box.addView(title, lp(-1, -2, 0, 0, 0, dp(8)));

        TextView msg = tv("අද phone date එකට අදාල Firestore data පමණක් මෙතැන live පෙන්වයි. වෙනත් දිනයක data නොපෙන්වයි.", 13, true, Color.rgb(185, 223, 242));
        msg.setGravity(Gravity.CENTER);
        msg.setLineSpacing(0, 1.15f);
        box.addView(msg, lp(-1, -2));
    }

    private void addRouteCard(GridLayout grid, RouteLive r, boolean active) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(13), dp(12), dp(13), dp(12));
        card.setBackground(routeBg(active));
        raise(card, active ? 10 : 7);
        card.setOnClickListener(v -> showRouteDialog(r));
        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = 0;
        glp.height = dp(190);
        glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        glp.setMargins(dp(5), dp(5), dp(5), dp(7));
        grid.addView(card, glp);

        card.addView(tv("ROUTE", 10, true, C_CYAN));
        TextView rn = tv(r.route, 21, true, C_TEXT);
        card.addView(rn, lp(-1, -2, 0, 0, 0, dp(2)));
        TextView routeName = tv(r.routeName, 11, true, Color.rgb(139, 200, 231));
        routeName.setSingleLine(true);
        routeName.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(routeName, lp(-1, -2, 0, 0, 0, dp(6)));
        LinearLayout two = new LinearLayout(this);
        two.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(two, lp(-1, -2, 0, dp(5), 0, dp(7)));
        addMiniMetric(two, "Last Weight", r.last + " kg", C_GREEN);
        addMiniMetric(two, "Total Weight", formatKg(r.total), C_TEXT);
        View line = new View(this); line.setBackgroundColor(Color.argb(35, 0, 217, 255));
        card.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        card.addView(tv("Last Customer", 9, true, C_MUTED), lp(-1, -2, 0, dp(8), 0, 0));
        card.addView(tv(r.customer, 13, true, C_TEXT));
    }

    private void addMiniMetric(LinearLayout row, String label, String value, int color) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        row.addView(box, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(tv(label, 9, true, C_MUTED));
        TextView val = tv(value, 13, true, color);
        if (color == C_GREEN) val.setShadowLayer(dp(6), 0, 0, C_GREEN);
        box.addView(val, lp(-1, -2, 0, dp(3), 0, 0));
    }

    private void showChart() {
        currentPage = "chart";
        renderNav();
        LinearLayout inner = scrollInner(pageScroll());
        LinearLayout tabs = new LinearLayout(this);
        tabs.setGravity(Gravity.CENTER);
        TextView a = tv("OVERVIEW      ", 12, true, C_MUTED);
        TextView b = tv("ANALYTICS", 12, true, C_CYAN);
        b.setShadowLayer(dp(8), 0, 0, C_CYAN);
        tabs.addView(a); tabs.addView(b);
        inner.addView(tabs, lp(-1, -2, 0, 0, 0, dp(14)));

        LinearLayout card1 = chartContainer(inner, "Route Number / Kg", "Today Live");
        card1.addView(new LineChartView(this), new LinearLayout.LayoutParams(-1, dp(285)));
        LinearLayout card2 = chartContainer(inner, "Route-wise Total Comparison (kg)", "Today⌄");
        card2.addView(new BarChartView(this), new LinearLayout.LayoutParams(-1, dp(350)));
    }

    private LinearLayout chartContainer(LinearLayout parent, String title, String right) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(13), dp(14), dp(14));
        card.setBackground(panelBg(dp(18), Color.argb(225, 7, 22, 45), Color.argb(242, 2, 8, 20), C_CYAN));
        raise(card, 9);
        parent.addView(card, lp(-1, -2, 0, 0, 0, dp(16)));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(row, lp(-1, -2, 0, 0, 0, dp(10)));
        TextView t = tv(title.toUpperCase(Locale.US), 14, true, C_CYAN);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView r = tv(right, 12, true, right.contains("Live") ? C_GREEN : C_TEXT);
        r.setPadding(dp(8), dp(4), dp(8), dp(4));
        r.setBackground(outlineBg(dp(7), Color.argb(20, 0, 217, 255), C_CYAN));
        raise(r, 3);
        row.addView(r);
        return card;
    }

    private void showQrPage() {
        currentPage = "qr";
        renderNav();
        LinearLayout inner = scrollInner(pageScroll());
        LinearLayout card = chartContainer(inner, "Route App Login QR Register", "QR");
        routeNoInput = field(card, "Route Number", "");
        routeNoInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        routeNoInput.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789"));
        routeNoInput.setShowSoftInputOnFocus(false);
        setupRouteNumberPopupKeypad(routeNoInput);
        routeNameInput = field(card, "Route Name", "");
        collectorInput = field(card, "Collector / යන කෙනාගේ නම", "");

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(actions, lp(-1, -2, 0, dp(12), 0, 0));
        Button gen = actionButton("Generate QR", C_GREEN); gen.setOnClickListener(v -> generateQr());
        Button prn = actionButton("Print QR", C_RED);
        prn.setOnClickListener(v -> {
            if (qrPrintInProgress) return;
            v.setEnabled(false);
            printLatestQr();
            handler.postDelayed(() -> v.setEnabled(true), 2200);
        });
        actions.addView(gen, new LinearLayout.LayoutParams(0, dp(50), 1));
        ((LinearLayout.LayoutParams)gen.getLayoutParams()).setMargins(0,0,dp(5),0);
        actions.addView(prn, new LinearLayout.LayoutParams(0, dp(50), 1));
        ((LinearLayout.LayoutParams)prn.getLayoutParams()).setMargins(dp(5),0,0,0);

        Button importText = actionButton("Import Routes Text", C_CYAN);
        importText.setOnClickListener(v -> importRouteTextFile());
        card.addView(importText, lp(-1, dp(50), 0, dp(10), 0, 0));

        Button importCustomers = actionButton("Import Customers to Firebase", C_GREEN);
        importCustomers.setOnClickListener(v -> importCustomerTextFile());
        card.addView(importCustomers, lp(-1, dp(50), 0, dp(8), 0, 0));

        Button exportPdf = actionButton("Save All QR as A4 PDF", C_PURPLE);
        exportPdf.setOnClickListener(v -> exportAllRouteQrPdf());
        card.addView(exportPdf, lp(-1, dp(50), 0, dp(8), 0, 0));

        Button manageRouteCustomers = actionButton("Manage Route Customers", Color.rgb(255, 122, 24));
        manageRouteCustomers.setOnClickListener(v -> showRouteCustomerManagerDialog());
        card.addView(manageRouteCustomers, lp(-1, dp(50), 0, dp(8), 0, 0));

        qrPreviewBox = new LinearLayout(this);
        qrPreviewBox.setOrientation(LinearLayout.VERTICAL);
        qrPreviewBox.setGravity(Gravity.CENTER);
        qrPreviewBox.setPadding(dp(12), dp(12), dp(12), dp(12));
        qrPreviewBox.setBackground(panelBg(dp(17), Color.WHITE, Color.WHITE, Color.WHITE));
        raise(qrPreviewBox, 8);
        card.addView(qrPreviewBox, lp(-1, -2, 0, dp(14), 0, 0));
        qrPreviewBox.setVisibility(View.GONE);
        TextView qTitle = tv("LAKSAKANDA TEA FACTORY", 15, true, Color.rgb(7, 21, 42));
        qTitle.setGravity(Gravity.CENTER);
        qrPreviewBox.addView(qTitle, lp(-1, -2));
        FrameLayout qrFrame = new FrameLayout(this);
        qrPreviewBox.addView(qrFrame, new LinearLayout.LayoutParams(dp(300), dp(300)));
        qrImageView = new ImageView(this);
        qrImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qrFrame.addView(qrImageView, new FrameLayout.LayoutParams(-1, -1));
        ImageView centerLogo = new ImageView(this);
        centerLogo.setImageResource(getResources().getIdentifier("vinds_logo_blue_clean_no_border", "drawable", getPackageName()));
        centerLogo.setBackgroundColor(Color.WHITE);
        centerLogo.setPadding(dp(2), dp(2), dp(2), dp(2));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(46), dp(46), Gravity.CENTER);
        qrFrame.addView(centerLogo, clp);
        qrRouteText = qrText(); qrNameText = qrText(); qrCollectorText = qrText();
        qrPreviewBox.addView(qrRouteText); qrPreviewBox.addView(qrNameText); qrPreviewBox.addView(qrCollectorText);

        LinearLayout listCard = chartContainer(inner, "Registered Route QR List", String.valueOf(registeredQR.size()));
        registeredList = new LinearLayout(this);
        registeredList.setOrientation(LinearLayout.VERTICAL);
        listCard.addView(registeredList, lp(-1, -2));
        renderRegisteredList();
        // Do not auto-generate on page open. User-entered QR is generated only by Generate/Print.
    }




    private void exportAllRouteQrPdf() {
        if (registeredQR.isEmpty()) {
            toast("Registered routes නැහැ");
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/pdf");
            i.putExtra(Intent.EXTRA_TITLE, "Laksakanda_Route_QR_A4_" + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date()) + ".pdf");
            startActivityForResult(i, REQ_EXPORT_QR_PDF);
        } catch (Exception e) {
            toast("PDF save location open failed");
        }
    }

    private void saveAllRouteQrPdf(Uri uri) {
        if (uri == null) return;
        if (registeredQR.isEmpty()) {
            toast("Registered routes නැහැ");
            return;
        }
        try {
            PdfDocument pdf = new PdfDocument();

            final int pageW = 595;  // A4 points at 72dpi
            final int pageH = 842;
            final int margin = 28;
            final int gap = 14;
            final int cols = 2;
            final int rows = 3;
            final int cardW = (pageW - margin * 2 - gap) / cols;
            final int cardH = (pageH - margin * 2 - gap * 2) / rows;

            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setColor(Color.rgb(7, 21, 42));
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

            int pageNo = 1;
            int index = 0;
            while (index < registeredQR.size()) {
                PdfDocument.Page page = pdf.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create());
                Canvas c = page.getCanvas();
                c.drawColor(Color.WHITE);

                textPaint.setTextSize(14);
                c.drawText("LAKSAKANDA TEA FACTORY - ROUTE QR LIST", pageW / 2f, 20, textPaint);

                for (int slot = 0; slot < cols * rows && index < registeredQR.size(); slot++, index++) {
                    RouteQR r = registeredQR.get(index);
                    int col = slot % cols;
                    int row = slot / cols;
                    float left = margin + col * (cardW + gap);
                    float top = margin + row * (cardH + gap) + 12;
                    float right = left + cardW;
                    float bottom = top + cardH;

                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.WHITE);
                    c.drawRoundRect(new RectF(left, top, right, bottom), 12, 12, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(1.6f);
                    paint.setColor(Color.rgb(0, 102, 102));
                    c.drawRoundRect(new RectF(left, top, right, bottom), 12, 12, paint);

                    textPaint.setTextSize(11);
                    textPaint.setColor(Color.rgb(0, 80, 60));
                    c.drawText("LAKSAKANDA TEA FACTORY", left + cardW / 2f, top + 18, textPaint);

                    Bitmap qr = addCenterLogoToQr(makeQr(r.payload == null || r.payload.trim().isEmpty() ? ("Laksakanda|" + r.routeNo + "|" + r.routeName + "|" + r.collector) : r.payload, 700));
                    int qrSize = Math.min(cardW - 46, cardH - 76);
                    float qrLeft = left + (cardW - qrSize) / 2f;
                    float qrTop = top + 25;
                    c.drawBitmap(qr, null, new RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), null);

                    textPaint.setColor(Color.BLACK);
                    textPaint.setTextSize(10);
                    c.drawText("Route: " + safePdfText(r.routeNo), left + cardW / 2f, bottom - 39, textPaint);
                    c.drawText("Name: " + safePdfText(r.routeName), left + cardW / 2f, bottom - 25, textPaint);
                    c.drawText("Collector: " + safePdfText(r.collector), left + cardW / 2f, bottom - 11, textPaint);
                }

                textPaint.setColor(Color.rgb(80, 80, 80));
                textPaint.setTextSize(8);
                c.drawText("Page " + pageNo, pageW / 2f, pageH - 10, textPaint);

                pdf.finishPage(page);
                pageNo++;
            }

            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new IOException("Cannot open output stream");
                pdf.writeTo(os);
            } finally {
                pdf.close();
            }
            toast("A4 QR PDF saved: " + registeredQR.size() + " routes");
        } catch (Exception e) {
            toast("QR PDF save failed: " + e.getMessage());
        }
    }

    private String safePdfText(String s) {
        if (s == null) return "-";
        String out = s.trim();
        return out.isEmpty() ? "-" : out;
    }

    private void setupRouteNumberPopupKeypad(EditText target) {
        target.setFocusable(true);
        target.setFocusableInTouchMode(true);
        target.setCursorVisible(true);
        target.setOnClickListener(v -> showRouteNumberKeypadPopup(target));
        target.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_UP) showRouteNumberKeypadPopup(target);
            return true;
        });
        target.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) showRouteNumberKeypadPopup(target);
        });
    }

    private void showRouteNumberKeypadPopup(EditText target) {
        if (routeNumberKeypadShowing) return;
        routeNumberKeypadShowing = true;
        final Dialog d = new Dialog(this);
        d.setOnDismissListener(dialog -> routeNumberKeypadShowing = false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(16));
        box.setBackground(panelBg(dp(18), Color.argb(245, 7, 22, 45), Color.argb(250, 2, 8, 20), C_CYAN));
        raise(box, 10);
        d.setContentView(box);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(top, lp(-1, -2, 0, 0, 0, dp(10)));

        TextView title = tv("ROUTE NUMBER", 18, true, C_CYAN);
        title.setShadowLayer(dp(8), 0, 0, C_CYAN);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        TextView close = tv("×", 25, true, Color.WHITE);
        close.setGravity(Gravity.CENTER);
        close.setBackground(panelBg(dp(16), C_RED, Color.rgb(113, 5, 18), C_RED));
        raise(close, 6);
        top.addView(close, new LinearLayout.LayoutParams(dp(36), dp(36)));
        close.setOnClickListener(v -> d.dismiss());

        TextView display = tv(target.getText() == null ? "" : target.getText().toString(), 28, true, C_TEXT);
        display.setGravity(Gravity.CENTER);
        display.setPadding(dp(8), 0, dp(8), 0);
        display.setBackground(outlineBg(dp(14), Color.argb(180, 2, 9, 22), C_CYAN));
        raise(display, 5);
        box.addView(display, lp(-1, dp(56), 0, 0, 0, dp(12)));

        GridLayout pad = new GridLayout(this);
        pad.setColumnCount(3);
        pad.setPadding(dp(5), dp(5), dp(5), dp(5));
        pad.setBackground(panelBg(dp(16), Color.argb(225, 6, 22, 44), Color.argb(245, 2, 8, 20), C_CYAN));
        raise(pad, 7);
        box.addView(pad, lp(-1, -2, 0, 0, 0, dp(12)));

        final StringBuilder value = new StringBuilder(target.getText() == null ? "" : target.getText().toString().replaceAll("[^0-9]", ""));
        String[] keys = {"1","2","3","4","5","6","7","8","9","C","0","⌫"};
        for (String k : keys) {
            TextView btn = tv(k, 22, true, C_TEXT);
            btn.setGravity(Gravity.CENTER);
            int bc = k.equals("C") ? C_RED : (k.equals("⌫") ? C_GOLD : C_CYAN);
            btn.setTextColor(bc);
            btn.setShadowLayer(dp(5), 0, 0, bc);
            btn.setBackground(outlineBg(dp(13), Color.argb(42, 0, 217, 255), bc));
            raise(btn, 5);
            btn.setOnClickListener(v -> {
                if (k.equals("C")) {
                    value.setLength(0);
                } else if (k.equals("⌫")) {
                    if (value.length() > 0) value.deleteCharAt(value.length() - 1);
                } else {
                    if (value.length() < 4) value.append(k);
                }
                display.setText(value.toString());
            });
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = 0;
            p.height = dp(52);
            p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            p.setMargins(dp(4), dp(4), dp(4), dp(4));
            pad.addView(btn, p);
        }

        Button ok = actionButton("OK", C_GREEN);
        ok.setOnClickListener(v -> {
            target.setText(value.toString());
            target.setSelection(target.getText().length());
            d.dismiss();
        });
        box.addView(ok, lp(-1, dp(52), 0, 0, 0, 0));

        d.show();
        Window win = d.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .88), -2);
        }
    }

    private void addRouteNumberKeypad(LinearLayout parent, EditText target) {
        TextView hint = tv("Route number keypad", 10, true, Color.rgb(139, 200, 231));
        hint.setGravity(Gravity.CENTER);
        parent.addView(hint, lp(-1, -2, 0, 0, 0, dp(5)));

        GridLayout pad = new GridLayout(this);
        pad.setColumnCount(3);
        pad.setPadding(dp(6), dp(6), dp(6), dp(6));
        pad.setBackground(panelBg(dp(16), Color.argb(220, 6, 22, 44), Color.argb(240, 2, 8, 20), C_CYAN));
        raise(pad, 7);
        parent.addView(pad, lp(-1, -2, 0, 0, 0, dp(10)));

        String[] keys = {"1","2","3","4","5","6","7","8","9","C","0","⌫"};
        for (String k : keys) {
            TextView btn = tv(k, 18, true, C_TEXT);
            btn.setGravity(Gravity.CENTER);
            btn.setTextColor(k.equals("C") ? C_RED : (k.equals("⌫") ? C_GOLD : C_CYAN));
            btn.setShadowLayer(dp(5), 0, 0, btn.getTextColors().getDefaultColor());
            btn.setBackground(outlineBg(dp(12), Color.argb(38, 0, 217, 255), btn.getTextColors().getDefaultColor()));
            raise(btn, 5);
            btn.setOnClickListener(v -> {
                String cur = target.getText() == null ? "" : target.getText().toString();
                if (k.equals("C")) {
                    target.setText("");
                } else if (k.equals("⌫")) {
                    if (cur.length() > 0) target.setText(cur.substring(0, cur.length() - 1));
                } else {
                    if (cur.length() < 4) target.setText(cur + k);
                }
                target.setSelection(target.getText().length());
            });
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = 0;
            p.height = dp(44);
            p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            p.setMargins(dp(4), dp(4), dp(4), dp(4));
            pad.addView(btn, p);
        }
    }

    private TextView qrText() {
        TextView t = tv("", 12, true, Color.BLACK);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private EditText field(LinearLayout parent, String label, String value) {
        parent.addView(tv(label, 11, true, Color.rgb(139, 200, 231)), lp(-1, -2, 0, dp(6), 0, dp(5)));
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextColor(C_TEXT);
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setPadding(dp(12), 0, dp(12), 0);
        e.setBackground(outlineBg(dp(12), Color.argb(180, 2, 9, 22), C_CYAN));
        raise(e, 4);
        parent.addView(e, lp(-1, dp(48), 0, 0, 0, dp(8)));
        return e;
    }

    private Button actionButton(String text, int color) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setSingleLine(false);
        b.setMaxLines(2);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setTextColor(Color.WHITE);
        b.setTextSize(13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        int top = ColorUtils.mix(color, Color.WHITE, 0.12f);
        int bottom = ColorUtils.mix(color, C_BG, 0.55f);
        b.setBackground(panelBg(dp(14), Color.argb(230, Color.red(top), Color.green(top), Color.blue(top)), Color.argb(235, Color.red(bottom), Color.green(bottom), Color.blue(bottom)), color));
        raise(b, 7);
        return b;
    }

    private void generateQr() {
        hideKeyboard();
        String no = clean(routeNoInput.getText().toString(), "");
        String name = clean(routeNameInput.getText().toString(), "");
        String collector = clean(collectorInput.getText().toString(), "");
        if (no.trim().isEmpty()) { toast("Route Number දාන්න"); return; }
        if (name.trim().isEmpty()) { toast("Route Name දාන්න"); return; }
        if (collector.trim().isEmpty()) { toast("Collector name දාන්න"); return; }
        try {
            // Keep QR payload very short so the printed/scanned QR remains clear.
            // Keep QR payload compact but use requested factory id.
            // Format: Laksakanda|routeNo|routeName|collectorName
            String payload = "Laksakanda|" + no + "|" + name + "|" + collector;

            latestQrBitmap = addCenterLogoToQr(makeQr(payload, 900));
            latestQr = new RouteQR(no, name, collector, payload);
            qrImageView.setImageBitmap(latestQrBitmap);
            qrRouteText.setText("Route: " + no);
            qrNameText.setText("Route Name: " + name);
            qrCollectorText.setText("Collector: " + collector);
            qrPreviewBox.setVisibility(View.VISIBLE);
            upsertRegistered(latestQr);
            syncRouteQrToFirestore(latestQr);
            renderRegisteredList();
            autoBackupRegisteredText();
            // After one QR is generated, clear input boxes for the next registration.
            routeNoInput.setText("");
            routeNameInput.setText("");
            collectorInput.setText("");
        } catch (Exception e) {
            toast("QR generate failed");
        }
    }

    private Bitmap makeQr(String data, int size) throws WriterException {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H);
        hints.put(EncodeHintType.MARGIN, 4);
        BitMatrix matrix = new QRCodeWriter().encode(data, BarcodeFormat.QR_CODE, size, size, hints);
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) bmp.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
        return bmp;
    }


    private Bitmap addCenterLogoToQr(Bitmap qr) {
        try {
            Bitmap logo = BitmapFactory.decodeResource(getResources(), getResources().getIdentifier("vinds_logo_blue_clean_no_border", "drawable", getPackageName()));
            if (logo == null) return qr;
            Bitmap out = qr.copy(Bitmap.Config.ARGB_8888, true);
            Canvas canvas = new Canvas(out);
            int size = out.getWidth();
            int box = Math.max(72, Math.round(size * 0.145f));
            int logoW = Math.round(box * 0.82f);
            int logoH = Math.max(1, Math.round(logoW * (logo.getHeight() / (float) logo.getWidth())));
            if (logoH > Math.round(box * 0.70f)) {
                logoH = Math.round(box * 0.70f);
                logoW = Math.max(1, Math.round(logoH * (logo.getWidth() / (float) logo.getHeight())));
            }
            int cx = size / 2;
            int cy = size / 2;
            Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
            white.setColor(Color.WHITE);
            canvas.drawRoundRect(cx - box/2f, cy - box/2f, cx + box/2f, cy + box/2f, box * .14f, box * .14f, white);
            Bitmap scaled = Bitmap.createScaledBitmap(logo, logoW, logoH, true);
            canvas.drawBitmap(scaled, cx - logoW / 2f, cy - logoH / 2f, null);
            return out;
        } catch (Exception e) {
            return qr;
        }
    }

    private void upsertRegistered(RouteQR item) {
        for (int i = 0; i < registeredQR.size(); i++) {
            if (registeredQR.get(i).routeNo.equalsIgnoreCase(item.routeNo)) { 
                registeredQR.set(i, item); 
                saveRegisteredQR(); 
                syncRouteQrToFirestore(item);
                return; 
            }
        }
        registeredQR.add(0, item);
        saveRegisteredQR();
        syncRouteQrToFirestore(item);
    }

    private void syncRouteQrToFirestore(RouteQR r) {
        try {
            FirebaseFirestore.getInstance().collection(FIRESTORE_FACTORIES)
                    .document(FIRESTORE_FACTORY_ID)
                    .collection("registeredRoutes")
                    .document(normalizeRouteNo(r.routeNo))
                    .set(r.toFirestoreMap());
        } catch (Exception ignored) {}
    }

    private void renderRegisteredList() {
        if (registeredList == null) return;
        registeredList.removeAllViews();
        if (registeredCountText != null) registeredCountText.setText(registeredQR.size() + " Routes");
        if (registeredQR.isEmpty()) {
            TextView empty = tv("No registered routes yet", 13, true, C_MUTED);
            registeredList.addView(empty, lp(-1, -2, 0, dp(8), 0, 0));
            return;
        }
        for (int i = 0; i < registeredQR.size(); i++) {
            RouteQR r = registeredQR.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(8), dp(9));
            row.setBackground(outlineBg(dp(12), Color.argb(18, 0, 217, 255), Color.argb(45, 0, 217, 255)));
            raise(row, 5);
            registeredList.addView(row, lp(-1, -2, 0, dp(4), 0, dp(4)));
            LinearLayout text = new LinearLayout(this); text.setOrientation(LinearLayout.VERTICAL);
            row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
            text.addView(tv(r.routeNo + " • " + r.routeName, 13, true, C_TEXT));
            text.addView(tv("Collector: " + r.collector, 11, true, Color.rgb(139, 200, 231)));
            Button view = actionButton("View", C_CYAN);
            int idx = i;
            view.setOnClickListener(v -> loadRegistered(idx));
            row.addView(view, new LinearLayout.LayoutParams(dp(62), dp(42)));
            Button del = actionButton("Delete", C_RED);
            del.setTextSize(12);
            del.setOnClickListener(v -> deleteRegistered(idx));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(72), dp(42));
            dlp.setMargins(dp(6), 0, 0, 0);
            row.addView(del, dlp);
        }
    }

    private void loadRegistered(int i) {
        if (i < 0 || i >= registeredQR.size()) return;
        RouteQR r = registeredQR.get(i);
        routeNoInput.setText(r.routeNo); routeNameInput.setText(r.routeName); collectorInput.setText(r.collector);
        generateQr();
    }

    private void deleteRegistered(int i) {
        if (i < 0 || i >= registeredQR.size()) return;
        RouteQR r = registeredQR.get(i);
        new AlertDialog.Builder(this)
                .setTitle("Delete QR")
                .setMessage("Delete QR for " + r.routeNo + "?")
                .setPositiveButton("Delete", (d, w) -> { 
                    String routeKey = normalizeRouteNo(r.routeNo);
                    registeredQR.remove(i); 
                    saveRegisteredQR(); 
                    renderRegisteredList(); 
                    FirebaseFirestore.getInstance().collection(FIRESTORE_FACTORIES)
                            .document(FIRESTORE_FACTORY_ID)
                            .collection("registeredRoutes")
                            .document(routeKey)
                            .delete();
                })
                .setNegativeButton("Cancel", null).show();
    }


    private void showOldDataPage() {
        currentPage = "olddata";
        renderNav();
        LinearLayout inner = scrollInner(pageScroll());
        LinearLayout card = chartContainer(inner, "Old Data", "Backup");
        TextView note = tv("Route Data folder එකේ daily JSON backups වලින් from/to දින අතර records මෙතැන පෙන්වයි.", 13, true, Color.rgb(185, 223, 242));
        note.setLineSpacing(0, 1.1f);
        note.setPadding(dp(12), dp(10), dp(12), dp(10));
        note.setBackground(outlineBg(dp(13), Color.argb(16, 0, 217, 255), Color.argb(40, 0, 217, 255)));
        raise(note, 4);
        card.addView(note, lp(-1, -2, 0, 0, 0, dp(12)));

        oldFromInput = field(card, "From Date", dateOffset(-6));
        oldToInput = field(card, "To Date", getPhoneDate());
        oldRouteInput = field(card, "Route Number (optional)", "");
        oldRouteInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        oldRouteInput.setShowSoftInputOnFocus(false);
        oldRouteInput.setOnClickListener(v -> showSmallRouteNumberInputDialog(oldRouteInput));
        setupDatePopup(oldFromInput);
        setupDatePopup(oldToInput);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(actions, lp(-1, -2, 0, dp(8), 0, dp(10)));
        Button load = actionButton("Load Old Data", C_GREEN);
        load.setOnClickListener(v -> loadOldDataRange());
        Button excel = actionButton("Download Excel", C_GOLD);
        excel.setOnClickListener(v -> exportOldDataExcel());
        actions.addView(load, new LinearLayout.LayoutParams(0, dp(54), 1));
        ((LinearLayout.LayoutParams)load.getLayoutParams()).setMargins(0,0,dp(5),0);
        actions.addView(excel, new LinearLayout.LayoutParams(0, dp(54), 1));
        ((LinearLayout.LayoutParams)excel.getLayoutParams()).setMargins(dp(5),0,0,0);

        LinearLayout monthActions = new LinearLayout(this);
        monthActions.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(monthActions, lp(-1, -2, 0, 0, 0, dp(10)));
        Button thisMonth = actionButton("This Month Route Report", C_PURPLE);
        thisMonth.setTextSize(11);
        thisMonth.setOnClickListener(v -> loadAndExportThisMonthReport());
        Button lastMonth = actionButton("Last Month Report", Color.rgb(255, 122, 24));
        lastMonth.setTextSize(11);
        lastMonth.setOnClickListener(v -> loadAndExportPreviousMonthReport());
        monthActions.addView(thisMonth, new LinearLayout.LayoutParams(0, dp(52), 1));
        ((LinearLayout.LayoutParams)thisMonth.getLayoutParams()).setMargins(0,0,dp(5),0);
        monthActions.addView(lastMonth, new LinearLayout.LayoutParams(0, dp(52), 1));
        ((LinearLayout.LayoutParams)lastMonth.getLayoutParams()).setMargins(dp(5),0,0,0);

        // Full Details button removed per owner request.

        LinearLayout c1 = chartContainer(inner, "Old Data Route Number / Kg", "From-To");
        c1.addView(new LineChartView(this), new LinearLayout.LayoutParams(-1, dp(285)));
        LinearLayout c2 = chartContainer(inner, "Old Data Route-wise Total (kg)", "From-To");
        c2.addView(new BarChartView(this), new LinearLayout.LayoutParams(-1, dp(350)));

        oldDataList = null;
        loadOldDataRange();
    }

    private void setupDatePopup(EditText target) {
        target.setShowSoftInputOnFocus(false);
        target.setOnClickListener(v -> showDatePickerFor(target));
        target.setOnTouchListener((v, e) -> { if (e.getAction() == android.view.MotionEvent.ACTION_UP) showDatePickerFor(target); return true; });
    }

    private void showDatePickerFor(EditText target) {
        Calendar cal = Calendar.getInstance();
        try { cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(target.getText().toString().trim())); } catch (Exception ignored) {}
        new DatePickerDialog(this, (view, y, m, d) -> {
            target.setText(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private String dateOffset(int days) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, days);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    private String monthStart(int offsetMonths) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.MONTH, offsetMonths);
        c.set(Calendar.DAY_OF_MONTH, 1);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    private String monthEnd(int offsetMonths) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.MONTH, offsetMonths);
        c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    private void loadAndExportThisMonthReport() {
        if (oldFromInput != null) oldFromInput.setText(monthStart(0));
        if (oldToInput != null) oldToInput.setText(monthEnd(0));
        loadOldDataRange();
        exportOldDataExcel();
    }

    private void loadAndExportPreviousMonthReport() {
        if (oldFromInput != null) oldFromInput.setText(monthStart(-1));
        if (oldToInput != null) oldToInput.setText(monthEnd(-1));
        loadOldDataRange();
        exportOldDataExcel();
    }

    private void loadOldDataRange() {
        String from = oldFromInput == null ? dateOffset(-6) : oldFromInput.getText().toString().trim();
        String to = oldToInput == null ? getPhoneDate() : oldToInput.getText().toString().trim();
        String routeFilter = oldRouteInput == null ? "" : normalizeRouteNo(oldRouteInput.getText().toString());
        oldCustomerChartPoints.clear();
        oldCompareRoutes.clear();
        if (oldDataList != null) oldDataList.removeAllViews();
        if (backupFolderUri == null) {
            if (oldDataList != null) oldDataList.addView(tv("Backup Location select කරලා Route Data backups save වුණාට පස්සේ old data පෙන්වයි.", 13, true, C_MUTED));
            return;
        }
        try {
            ArrayList<JSONObject> files = readRouteDataBackups(from, to);
            HashMap<String, Integer> routeTotals = new HashMap<>();
            int recordIndex = 0;
            int totalRecords = 0;
            int totalKg = 0;
            for (JSONObject day : files) {
                String date = day.optString("date", "-");
                JSONArray records = day.optJSONArray("records");
                if (records == null) continue;
                for (int i = 0; i < records.length(); i++) {
                    JSONObject r = records.optJSONObject(i);
                    if (r == null) continue;
                    String routeNo = r.optString("routeNo", "-");
                    if (!routeFilter.isEmpty() && !normalizeRouteNo(routeNo).equals(routeFilter)) continue;
                    String routeName = r.optString("routeName", "-");
                    String customerNo = r.optString("customerNo", "-");
                    String customerName = r.optString("customerName", "-");
                    int kg = r.optInt("netKg", r.optInt("grossKg", 0));
                    totalKg += kg; totalRecords++; recordIndex++;
                    routeTotals.put(routeNo, routeTotals.containsKey(routeNo) ? routeTotals.get(routeNo) + kg : kg);
                    addOldRecordRow(date, routeNo, routeName, customerNo, customerName, kg, formatDisplayTime(r.optString("time", "")));
                }
            }
            int[] colors = {C_CYAN, Color.rgb(16,141,255), C_GREEN, C_PURPLE, Color.rgb(255,70,209), Color.rgb(255,122,24), C_GOLD, Color.rgb(0,224,184)};
            ArrayList<String> keys = new ArrayList<>(routeTotals.keySet());
            Collections.sort(keys, (a,b) -> safeRouteInt(a)-safeRouteInt(b));
            for (int i=0;i<keys.size();i++) {
                String rn = keys.get(i);
                int total = routeTotals.get(rn);
                oldCustomerChartPoints.add(new CustomerChartPoint(rn, total, safeRouteInt(rn)));
                oldCompareRoutes.add(new RouteCompare(rn, total, colors[i % colors.length]));
            }
            if (oldDataList != null && totalRecords == 0) oldDataList.addView(tv("Selected date range එකට backup data නැහැ", 13, true, C_MUTED));
            if (oldDataList != null && totalRecords > 0) {
                TextView sum = tv("Total Records: " + totalRecords + "   Total: " + formatKg(totalKg), 15, true, C_GREEN);
                sum.setGravity(Gravity.CENTER);
                sum.setShadowLayer(dp(6),0,0,C_GREEN);
                oldDataList.addView(sum, 0, lp(-1, -2, 0, 0, 0, dp(10)));
            }
            if (currentPage.equals("olddata")) {
                // redraw page once with chart arrays loaded, but avoid recursive infinite calls by invalidating only charts/list when possible
                content.post(() -> { for (int i=0;i<content.getChildCount();i++) content.getChildAt(i).invalidate(); });
            }
        } catch (Exception e) {
            if (oldDataList != null) oldDataList.addView(tv("Old data load failed: " + e.getMessage(), 13, true, C_RED));
        }
    }

    private void addOldRecordRow(String date, String routeNo, String routeName, String customerNo, String customerName, int kg, String time) {
        if (oldDataList == null) return;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        row.setBackground(outlineBg(dp(12), Color.argb(18, 0, 217, 255), Color.argb(45, 0, 217, 255)));
        raise(row, 4);
        oldDataList.addView(row, lp(-1, -2, 0, 0, 0, dp(7)));
        row.addView(tv(date + (time == null || time.isEmpty() ? "" : "  " + time), 10, true, C_MUTED));
        row.addView(tv("Route " + routeNo + " - " + routeName, 13, true, C_CYAN));
        row.addView(tv("Customer: " + customerNo + " - " + customerName + "     Net: " + kg + " kg", 13, true, C_TEXT));
    }


    private void showSettings() {
        currentPage = "settings";
        renderNav();
        LinearLayout inner = scrollInner(pageScroll());
        LinearLayout settings = chartContainer(inner, "Owner App Settings", "Status");
        updateConnectionStatusFlags();
        GridLayout grid = new GridLayout(this); grid.setColumnCount(2); settings.addView(grid, lp(-1, -2));
        addInfoBox(grid, "Firebase", firebaseReadConnected ? "Connected" : "Disconnected");
        addInfoBox(grid, "Auth Email", getSignedInEmail());
        addInfoBox(grid, "Local Backup", localBackupConnected ? "Connected" : "Disconnected");
        addInfoBox(grid, "Owner App", "Active");

        LinearLayout auth = chartContainer(inner, "Firebase Login / Allowed Emails", "Admin");
        authStatusText = tv(getAuthStatusLine(), 13, true, Color.rgb(185, 223, 242));
        authStatusText.setPadding(dp(12), dp(10), dp(12), dp(10));
        authStatusText.setBackground(outlineBg(dp(13), Color.argb(16, 0, 217, 255), Color.argb(40, 0, 217, 255)));
        raise(authStatusText, 4);
        auth.addView(authStatusText, lp(-1, -2, 0, 0, 0, dp(10)));

        Button autoEmailLogin = actionButton("Owner Auto Email Login", C_PURPLE);
        autoEmailLogin.setOnClickListener(v -> attemptOwnerAutoEmailLogin());
        auth.addView(autoEmailLogin, lp(-1, dp(54), 0, 0, 0, dp(8)));

        Button manualEmailLogin = actionButton("Owner Email Login", C_CYAN);
        manualEmailLogin.setOnClickListener(v -> showOwnerEmailLoginDialog());
        auth.addView(manualEmailLogin, lp(-1, dp(54), 0, 0, 0, dp(8)));

        Button signOut = actionButton("Sign Out", C_RED);
        signOut.setOnClickListener(v -> ownerGoogleSignOut());
        auth.addView(signOut, lp(-1, dp(54), 0, 0, 0, dp(8)));

        Button addEmail = actionButton("Register Allowed Gmail", C_CYAN);
        addEmail.setOnClickListener(v -> showAllowedUserDialog(null));
        auth.addView(addEmail, lp(-1, dp(54), 0, 0, 0, dp(8)));

        Button refreshEmails = actionButton("Refresh Allowed Gmail List", C_GOLD);
        refreshEmails.setOnClickListener(v -> loadAllowedUsersList());
        auth.addView(refreshEmails, lp(-1, dp(54), 0, 0, 0, dp(10)));

        allowedUsersList = new LinearLayout(this);
        allowedUsersList.setOrientation(LinearLayout.VERTICAL);
        auth.addView(allowedUsersList, lp(-1, -2, 0, 0, 0, dp(12)));
        loadAllowedUsersList();

        LinearLayout newCustomers = chartContainer(inner, "New Customer Requests", "Pending: " + newCustomerPendingCount);
        TextView reqInfo = tv("Route App එකෙන් customer number නැතුව save කළ අය මෙතැන පෙන්වයි. Row එක click කරලා customer number දාලා approve කරන්න.", 12, true, Color.rgb(185, 223, 242));
        reqInfo.setPadding(dp(10), dp(8), dp(10), dp(8));
        reqInfo.setBackground(outlineBg(dp(12), Color.argb(18, 255, 122, 24), Color.argb(60, 255, 122, 24)));
        newCustomers.addView(reqInfo, lp(-1, -2, 0, 0, 0, dp(8)));
        Button refreshNew = actionButton("Refresh New Customer Requests", Color.rgb(255, 122, 24));
        refreshNew.setOnClickListener(v -> loadNewCustomerRequests());
        newCustomers.addView(refreshNew, lp(-1, dp(52), 0, 0, 0, dp(8)));
        newCustomerRequestList = new LinearLayout(this);
        newCustomerRequestList.setOrientation(LinearLayout.VERTICAL);
        newCustomers.addView(newCustomerRequestList, lp(-1, -2));
        loadNewCustomerRequests();

        LinearLayout resetCard = chartContainer(inner, "Special Factory Reset", "NLK2122");
        TextView resetInfo = tv("මුල සිට app දෙක භාවිතා කිරීමට Firebase live/customer/route/request data clear කරන්න. allowedUsers/admin Gmail නොමකයි. Backup folder එක select කර තිබේ නම් local/Drive folder files මකන්නත් option එක දෙයි.", 12, true, Color.rgb(255, 190, 190));
        resetInfo.setPadding(dp(10), dp(8), dp(10), dp(8));
        resetInfo.setBackground(outlineBg(dp(12), Color.argb(25, 195, 21, 34), Color.argb(55, 195, 21, 34)));
        resetCard.addView(resetInfo, lp(-1, -2, 0, 0, 0, dp(8)));
        Button resetAll = actionButton("CLEAR FIREBASE / BACKUP DATA", C_RED);
        resetAll.setOnClickListener(v -> showFactoryResetDialog());
        resetCard.addView(resetAll, lp(-1, dp(54), 0, 0, 0, dp(12)));

        LinearLayout backup = chartContainer(inner, "QR / Route Data Backup", registeredQR.size() + " Routes");
        TextView info = tv("Registered QR backup සහ daily Route Data auto backup මෙතැනින් control වෙනවා. Backup Location select කළාම එහි Route Data folder එකක් auto හැදෙයි. Google Drive folder එකක් select කළොත් ඒ folder එකටම daily JSON backup save වෙනවා.", 13, true, Color.rgb(185, 223, 242));
        info.setLineSpacing(0, 1.1f);
        info.setPadding(dp(12), dp(10), dp(12), dp(10));
        info.setBackground(outlineBg(dp(13), Color.argb(16, 0, 217, 255), Color.argb(40, 0, 217, 255)));
        raise(info, 4);
        backup.addView(info, lp(-1, -2, 0, 0, 0, dp(12)));

        LinearLayout loc = new LinearLayout(this); loc.setOrientation(LinearLayout.VERTICAL); loc.setPadding(dp(12), dp(10), dp(12), dp(10));
        loc.setBackground(outlineBg(dp(14), Color.argb(18, 0, 217, 255), Color.argb(55, 0, 217, 255)));
        raise(loc, 5);
        backup.addView(loc, lp(-1, -2, 0, 0, 0, dp(12)));
        loc.addView(tv("Backup Location", 10, true, C_MUTED));
        backupLocationText = tv(getBackupLocationLabel(), 14, true, C_TEXT);
        loc.addView(backupLocationText, lp(-1, -2, 0, dp(5), 0, 0));

        Button select = actionButton("Select Backup Location", C_GREEN);
        select.setOnClickListener(v -> selectBackupFolder());
        backup.addView(select, lp(-1, dp(54), 0, 0, 0, dp(10)));

        Button back = actionButton("Backup JSON", C_GOLD);
        back.setOnClickListener(v -> backupQRData());
        backup.addView(back, lp(-1, dp(54), 0, 0, 0, dp(10)));

        Button restore = actionButton("Restore Backup", C_RED);
        restore.setOnClickListener(v -> restoreQRData());
        backup.addView(restore, lp(-1, dp(54), 0, 0, 0, dp(14)));

        LinearLayout printer = chartContainer(inner, "Printer Device Setup", printerConnected ? "Connected" : "Disconnected");
        TextView printerInfo = tv(getPrinterLabel(), 13, true, Color.rgb(185, 223, 242));
        printerInfo.setPadding(dp(12), dp(10), dp(12), dp(10));
        printerInfo.setBackground(outlineBg(dp(13), Color.argb(16, 0, 217, 255), Color.argb(40, 0, 217, 255)));
        raise(printerInfo, 4);
        printer.addView(printerInfo, lp(-1, -2, 0, 0, 0, dp(12)));
        Button setPrinter = actionButton("Select Bluetooth Printer", C_GREEN);
        setPrinter.setOnClickListener(v -> selectPrinterDevice());
        printer.addView(setPrinter, lp(-1, dp(54), 0, 0, 0, dp(10)));
        Button testPrinter = actionButton("Test Printer Print", C_RED);
        testPrinter.setOnClickListener(v -> testSelectedPrinterPrint());
        printer.addView(testPrinter, lp(-1, dp(54), 0, 0, 0, 0));
    }


    private void setupFirebaseAuth() {
        try {
            FirebaseApp.initializeApp(this);
            firebaseAuth = FirebaseAuth.getInstance();
            GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken("280411824617-fqo9ltj48c16363a841o5p2egaqmgolg.apps.googleusercontent.com")
                    .requestEmail()
                    .build();
            googleSignInClient = GoogleSignIn.getClient(this, gso);
        } catch (Exception ignored) {}
    }

    private String getSignedInEmail() {
        try {
            FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
            if (u != null && u.getEmail() != null && !u.getEmail().trim().isEmpty()) return u.getEmail();
        } catch (Exception ignored) {}
        return "-";
    }

    private String getAuthStatusLine() {
        String email = getSignedInEmail();
        if (!email.equals("-")) return "Signed in: " + email + "  |  Allowed Gmail list එක manage කරන්න පුළුවන්.";
        return "Not signed in. Auto Email Login හෝ Owner Email Login භාවිතා කරන්න.";
    }

    private void refreshAuthStatusUi() {
        if (authStatusText != null) authStatusText.setText(getAuthStatusLine());
        if (currentPage.equals("settings")) {
            updateConnectionStatusFlags();
        }
    }


    private void attemptOwnerAutoEmailLogin() {
        try {
            if (firebaseAuth == null) firebaseAuth = FirebaseAuth.getInstance();
            FirebaseUser current = firebaseAuth.getCurrentUser();
            if (current != null && current.getEmail() != null && current.getEmail().equalsIgnoreCase(AUTO_OWNER_EMAIL)) {
                refreshAuthStatusUi();
                startFirebaseRouteSync();
                listenNewCustomerRequestsCount();
                return;
            }
            firebaseAuth.signInWithEmailAndPassword(AUTO_OWNER_EMAIL, AUTO_OWNER_PASSWORD)
                    .addOnSuccessListener(result -> {
                        toast("Owner auto login OK");
                        refreshAuthStatusUi();
                        startFirebaseRouteSync();
                        listenNewCustomerRequestsCount();
                        if ("settings".equals(currentPage)) showSettings();
                    })
                    .addOnFailureListener(e -> {
                        refreshAuthStatusUi();
                        toast("Owner auto login failed. Settings > Owner Email Login බලන්න.");
                    });
        } catch (Exception e) {
            toast("Owner auto login error: " + e.getMessage());
        }
    }

    private void showOwnerEmailLoginDialog() {
        try {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(18);
            box.setPadding(pad, pad, pad, pad);

            TextView hint = tv("Google Sign-In error 10 නම් Email/Password login භාවිතා කරන්න.", 13, true, Color.rgb(40, 70, 90));
            box.addView(hint, lp(-1, -2, 0, 0, 0, dp(10)));

            EditText email = new EditText(this);
            email.setHint("Email");
            email.setSingleLine(true);
            email.setText(AUTO_OWNER_EMAIL);
            box.addView(email, lp(-1, -2, 0, 0, 0, dp(8)));

            EditText pass = new EditText(this);
            pass.setHint("Password");
            pass.setSingleLine(true);
            pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            pass.setText(AUTO_OWNER_PASSWORD);
            box.addView(pass, lp(-1, -2, 0, 0, 0, dp(8)));

            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle("Owner Email Login")
                    .setView(box)
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Login", null)
                    .create();
            dialog.setOnShowListener(d -> {
                Button b = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                b.setOnClickListener(v -> {
                    String em = email.getText().toString().trim();
                    String pw = pass.getText().toString();
                    if (em.isEmpty() || pw.isEmpty()) {
                        toast("Email/password දෙකම දාන්න");
                        return;
                    }
                    if (firebaseAuth == null) firebaseAuth = FirebaseAuth.getInstance();
                    firebaseAuth.signInWithEmailAndPassword(em, pw)
                            .addOnSuccessListener(result -> {
                                toast("Owner email login OK");
                                refreshAuthStatusUi();
                                startFirebaseRouteSync();
                                listenNewCustomerRequestsCount();
                                dialog.dismiss();
                                if ("settings".equals(currentPage)) showSettings();
                            })
                            .addOnFailureListener(e -> toast("Owner email login failed: " + e.getMessage()));
                });
            });
            dialog.show();
        } catch (Exception e) {
            toast("Owner email login error: " + e.getMessage());
        }
    }

    private void startOwnerGoogleSignIn() {
        try {
            if (googleSignInClient == null) setupFirebaseAuth();
            startActivityForResult(googleSignInClient.getSignInIntent(), REQ_GOOGLE_SIGN_IN);
        } catch (Exception e) {
            toast("Google Sign-In open failed: " + e.getMessage());
        }
    }

    private void handleOwnerGoogleSignIn(Intent data) {
        try {
            Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
            GoogleSignInAccount account = task.getResult(ApiException.class);
            if (account == null || account.getIdToken() == null) {
                toast("Google Sign-In failed");
                return;
            }
            if (firebaseAuth == null) firebaseAuth = FirebaseAuth.getInstance();
            firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(account.getIdToken(), null))
                    .addOnSuccessListener(result -> {
                        toast("Firebase login OK: " + getSignedInEmail());
                        refreshAuthStatusUi();
                        loadAllowedUsersList();
                        startFirebaseRouteSync();
                    })
                    .addOnFailureListener(e -> toast("Firebase login failed: " + e.getMessage()));
        } catch (Exception e) {
            toast("Google Sign-In failed: " + e.getMessage());
        }
    }

    private void ownerGoogleSignOut() {
        try {
            if (firebaseAuth == null) firebaseAuth = FirebaseAuth.getInstance();
            firebaseAuth.signOut();
            if (googleSignInClient != null) googleSignInClient.signOut();
            toast("Signed out");
            refreshAuthStatusUi();
            if (allowedUsersList != null) allowedUsersList.removeAllViews();
        } catch (Exception e) {
            toast("Sign out failed");
        }
    }

    private void showAllowedUserDialog(String currentEmail) {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(panelBg(dp(18), Color.argb(245, 7, 22, 45), Color.argb(250, 2, 8, 20), C_CYAN));
        raise(box, 10);
        d.setContentView(box);

        TextView title = tv(currentEmail == null ? "Register Allowed Gmail" : "Edit Allowed Gmail", 19, true, C_CYAN);
        title.setGravity(Gravity.CENTER);
        title.setShadowLayer(dp(8), 0, 0, C_CYAN);
        box.addView(title, lp(-1, -2, 0, 0, 0, dp(12)));

        EditText email = field(box, "Gmail Address", currentEmail == null ? "" : currentEmail);
        email.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText role = field(box, "Role", "collector");

        Button save = actionButton("Save Allowed Gmail", C_GREEN);
        save.setOnClickListener(v -> {
            String e = email.getText() == null ? "" : email.getText().toString().trim().toLowerCase(Locale.US);
            String r = role.getText() == null ? "collector" : role.getText().toString().trim();
            if (e.isEmpty() || !e.contains("@")) {
                toast("Valid Gmail address එකක් දාන්න");
                return;
            }
            saveAllowedUser(e, r.isEmpty() ? "collector" : r);
            d.dismiss();
        });
        box.addView(save, lp(-1, dp(54), 0, dp(10), 0, dp(8)));

        Button cancel = actionButton("Cancel", C_RED);
        cancel.setOnClickListener(v -> d.dismiss());
        box.addView(cancel, lp(-1, dp(50), 0, 0, 0, 0));

        d.show();
        Window win = d.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .92), -2);
        }
    }

    private void saveAllowedUser(String email, String role) {
        try {
            if (getSignedInEmail().equals("-")) {
                toast("මුලින් Owner Email Login / Auto Login කරන්න");
                return;
            }
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            HashMap<String, Object> data = new HashMap<>();
            data.put("email", email);
            data.put("role", role);
            data.put("active", true);
            data.put("factoryId", FIRESTORE_FACTORY_ID);
            data.put("updatedAt", System.currentTimeMillis());
            data.put("updatedBy", getSignedInEmail());

            db.collection(FIRESTORE_FACTORIES)
                    .document(FIRESTORE_FACTORY_ID)
                    .collection("allowedUsers")
                    .document(email)
                    .set(data)
                    .addOnSuccessListener(v -> {
                        toast("Allowed Gmail saved");
                        loadAllowedUsersList();
                    })
                    .addOnFailureListener(e -> toast("Save failed: " + e.getMessage()));
        } catch (Exception e) {
            toast("Save failed: " + e.getMessage());
        }
    }

    private void deleteAllowedUser(String email) {
        if (email == null || email.trim().isEmpty()) return;
        if (email.equalsIgnoreCase(getSignedInEmail())) {
            toast("දැන් login වෙලා තියෙන email එක delete කරන්න එපා");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Delete Allowed Gmail")
                .setMessage("Remove access for " + email + "?")
                .setPositiveButton("Delete", (d, w) -> {
                    FirebaseFirestore.getInstance()
                            .collection(FIRESTORE_FACTORIES)
                            .document(FIRESTORE_FACTORY_ID)
                            .collection("allowedUsers")
                            .document(email)
                            .delete()
                            .addOnSuccessListener(v -> {
                                toast("Deleted");
                                loadAllowedUsersList();
                            })
                            .addOnFailureListener(e -> toast("Delete failed: " + e.getMessage()));
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void loadAllowedUsersList() {
        if (allowedUsersList == null) return;
        allowedUsersList.removeAllViews();
        if (getSignedInEmail().equals("-")) {
            allowedUsersList.addView(tv("Allowed Gmail list බලන්න/වෙනස් කරන්න Owner Email Login අවශ්‍යයි.", 12, true, C_MUTED));
            return;
        }
        try {
            FirebaseFirestore.getInstance()
                    .collection(FIRESTORE_FACTORIES)
                    .document(FIRESTORE_FACTORY_ID)
                    .collection("allowedUsers")
                    .get()
                    .addOnSuccessListener(q -> {
                        if (allowedUsersList == null) return;
                        allowedUsersList.removeAllViews();
                        if (q.isEmpty()) {
                            allowedUsersList.addView(tv("No allowed emails. Firebase Console එකෙන් admin email එක මුලින්ම add කරන්න.", 12, true, C_RED));
                            return;
                        }
                        for (DocumentSnapshot doc : q.getDocuments()) {
                            String email = doc.getId();
                            String role = docString(doc, "role", "collector");
                            addAllowedUserRow(email, role);
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (allowedUsersList != null) allowedUsersList.addView(tv("Allowed list load failed. Rules/admin email බලන්න: " + e.getMessage(), 12, true, C_RED));
                    });
        } catch (Exception e) {
            allowedUsersList.addView(tv("Allowed list error: " + e.getMessage(), 12, true, C_RED));
        }
    }

    private void addAllowedUserRow(String email, String role) {
        if (allowedUsersList == null) return;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(8), dp(8), dp(8));
        row.setBackground(outlineBg(dp(12), Color.argb(18, 0, 217, 255), Color.argb(45, 0, 217, 255)));
        raise(row, 5);
        allowedUsersList.addView(row, lp(-1, -2, 0, dp(4), 0, dp(4)));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        text.addView(tv(email, 13, true, C_TEXT));
        text.addView(tv("Role: " + role, 11, true, Color.rgb(139, 200, 231)));

        Button edit = actionButton("Edit", C_CYAN);
        edit.setTextSize(11);
        edit.setOnClickListener(v -> showAllowedUserDialog(email));
        row.addView(edit, new LinearLayout.LayoutParams(dp(58), dp(42)));

        Button del = actionButton("Delete", C_RED);
        del.setTextSize(10);
        del.setOnClickListener(v -> deleteAllowedUser(email));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(70), dp(42));
        dlp.setMargins(dp(6), 0, 0, 0);
        row.addView(del, dlp);
    }


    private void updateLiveStateText() {
        if (liveStateText == null) return;
        boolean signed = false;
        try { signed = FirebaseAuth.getInstance().getCurrentUser() != null; } catch (Exception ignored) {}
        if (signed && firebaseReadConnected) {
            liveStateText.setText("● LIVE STATE FIREBASE CONNECTED      ");
            liveStateText.setTextColor(C_GREEN);
            liveStateText.setShadowLayer(dp(6), 0, 0, C_GREEN);
        } else if (signed) {
            liveStateText.setText("● LIVE STATE WAITING FIREBASE      ");
            liveStateText.setTextColor(C_GOLD);
            liveStateText.setShadowLayer(dp(6), 0, 0, C_GOLD);
        } else {
            liveStateText.setText("● LIVE STATE DISCONNECTED      ");
            liveStateText.setTextColor(C_RED);
            liveStateText.setShadowLayer(dp(6), 0, 0, C_RED);
        }
    }

    private void updateConnectionStatusFlags() {
        localBackupConnected = backupFolderUri != null || getPreferences(MODE_PRIVATE).getString("backupFolderUri", null) != null;
        String saved = getPreferences(MODE_PRIVATE).getString("backupFolderUri", "");
        String label = backupFolderUri == null ? saved : backupFolderUri.toString();
        googleDriveConnected = label.toLowerCase(Locale.US).contains("com.google.android.apps.docs")
                || label.toLowerCase(Locale.US).contains("drive");
        try {
            if (FirebaseAuth.getInstance().getCurrentUser() != null && firebaseReadConnected) firebaseReadConnected = true;
        } catch (Exception ignored) {}
        updateLiveStateText();
    }

    private void addInfoBox(GridLayout grid, String label, String value) {
        addInfoBoxInternal(grid, label, value, 1, dp(88), 15);
    }

    private void addInfoBoxWide(GridLayout grid, String label, String value) {
        // Last Updated box: two-column width, lower height for better popup balance.
        addInfoBoxInternal(grid, label, value, 2, dp(62), 14);
    }

    private void addInfoBoxInternal(GridLayout grid, String label, String value, int colSpan, int minHeight, int valueSp) {
        LinearLayout box = infoBoxView(label, value, minHeight, valueSp);
        GridLayout.LayoutParams p = new GridLayout.LayoutParams();
        p.width = 0;
        p.height = GridLayout.LayoutParams.WRAP_CONTENT;
        p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, colSpan, 1f);
        p.setMargins(dp(4), dp(4), dp(4), dp(7));
        grid.addView(box, p);
    }

    private LinearLayout infoBoxView(String label, String value, int minHeight, int valueSp) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(7), dp(12), dp(7));
        box.setMinimumHeight(minHeight);
        box.setBackground(outlineBg(dp(12), Color.argb(26, 0, 217, 255), Color.argb(70, 0, 217, 255)));
        raise(box, 6);
        TextView lab = tv(label, 10, true, C_MUTED);
        lab.setSingleLine(false);
        box.addView(lab);
        TextView val = tv(value == null ? "-" : value, valueSp, true, C_TEXT);
        val.setSingleLine(false);
        val.setMaxLines(4);
        val.setEllipsize(null);
        val.setIncludeFontPadding(true);
        box.addView(val, lp(-1, -2, 0, dp(4), 0, 0));
        return box;
    }

    private void renderNav() {
        if (bottomNav == null) return;
        bottomNav.removeAllViews();
        navButton("⌂", "Home", "home", () -> showHome());
        navButton("⌁", "Chart", "chart", () -> showChart());
        navButton("▦", "QR", "qr", () -> showQrPage());
        navButton("▤", "Old Data", "olddata", () -> showOldDataPage());
        navButton("⚙", "Settings", "settings", () -> showSettings());
    }

    private void navButton(String icon, String label, String page, Runnable action) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, dp(4), 0, dp(4));
        boolean active = page.equals(currentPage);
        b.setBackground(active ? outlineBg(dp(14), Color.argb(28, 0, 217, 255), Color.argb(40, 0, 217, 255)) : new ColorDrawable(Color.TRANSPARENT));
        if (active) raise(b, 5);
        b.setOnClickListener(v -> action.run());
        TextView ic = tv(icon, 20, true, active ? C_CYAN : Color.rgb(157, 185, 209)); ic.setGravity(Gravity.CENTER);
        TextView la = tv(label, 9, true, active ? C_CYAN : Color.rgb(157, 185, 209)); la.setGravity(Gravity.CENTER);
        if (active) { ic.setShadowLayer(dp(8), 0, 0, C_CYAN); la.setShadowLayer(dp(8), 0, 0, C_CYAN); }
        b.addView(ic);
        b.addView(la);
        FrameLayout wrap = new FrameLayout(this);
        wrap.addView(b, new FrameLayout.LayoutParams(-1, -1));
        if ("settings".equals(page) && newCustomerPendingCount > 0) {
            TextView badge = tv(String.valueOf(newCustomerPendingCount), 10, true, Color.WHITE);
            badge.setGravity(Gravity.CENTER);
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(C_RED);
            gd.setCornerRadius(dp(10));
            badge.setBackground(gd);
            int size = dp(18);
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            blp.topMargin = dp(2);
            blp.leftMargin = dp(15);
            wrap.addView(badge, blp);
        }
        bottomNav.addView(wrap, new LinearLayout.LayoutParams(0, -1, 1));
    }

    private void showRouteDialog(RouteLive r) {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(panelBg(dp(18), Color.argb(245, 7, 22, 45), Color.argb(250, 2, 8, 20), C_CYAN));
        raise(box, 10);
        d.setContentView(box);
        Window w = d.getWindow();
        TextView close = tv("×", 28, true, Color.WHITE); close.setGravity(Gravity.CENTER); close.setBackground(panelBg(dp(18), C_RED, Color.rgb(113, 5, 18), C_RED)); raise(close, 6);
        close.setOnClickListener(v -> d.dismiss());
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); box.addView(top, lp(-1, -2, 0, 0, 0, dp(12)));
        TextView title = tv("ROUTE " + r.route + " - " + r.routeName, 20, true, C_CYAN); title.setShadowLayer(dp(8), 0, 0, C_CYAN); top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(close, new LinearLayout.LayoutParams(dp(38), dp(38)));
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        box.addView(grid, lp(-1, -2));
        addInfoBox(grid, "Route Name", r.routeName);
        addInfoBox(grid, "Last Weight", r.last + " kg");
        addInfoBox(grid, "Total Weight", formatKg(r.total));
        addInfoBox(grid, "Last Customer", r.customer);
        LinearLayout customerStatBox = infoBoxView("Finished / Registered", getFinishedCustomerCount(r.route) + "/...", dp(58), 18);
        box.addView(customerStatBox, lp(-1, -2, dp(4), dp(2), dp(4), dp(4)));
        loadRegisteredCustomerCountForRoute(r.route, customerStatBox);

        // Full-width Last Updated box: lower height, two-column width visually.
        LinearLayout updatedBox = infoBoxView("Last Updated", formatRouteDialogTime(r.time), dp(58), 14);
        box.addView(updatedBox, lp(-1, -2, dp(4), dp(2), dp(4), 0));
        d.show();
        Window win = d.getWindow(); if (win != null) { win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .92), -2); }
    }


    private int getFinishedCustomerCount(String routeNo) {
        HashSet<String> set = new HashSet<>();
        String rn = normalizeRouteNo(routeNo);
        ArrayList<RecordBackupItem> list = firestoreRecordBackupMap.get(rn);
        if (list != null) {
            for (RecordBackupItem item : list) {
                String c = item.customerNo == null ? "" : item.customerNo.trim();
                if (!c.isEmpty()) set.add(c);
            }
        }
        return set.size();
    }

    private void loadRegisteredCustomerCountForRoute(String routeNo, LinearLayout statBox) {
        if (statBox == null || statBox.getChildCount() < 2) return;
        TextView value = (TextView) statBox.getChildAt(1);
        String rn = normalizeRouteNo(routeNo);
        FirebaseFirestore.getInstance().collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID)
                .collection("routeCustomers").document(rn).collection("customers")
                .get().addOnSuccessListener(q -> {
                    int active = 0;
                    for (DocumentSnapshot d : q.getDocuments()) {
                        boolean deleted = Boolean.TRUE.equals(d.get("deleted"));
                        boolean inactive = Boolean.FALSE.equals(d.get("isActive")) || Boolean.FALSE.equals(d.get("active"));
                        if (!deleted && !inactive) active++;
                    }
                    value.setText(getFinishedCustomerCount(rn) + "/" + active);
                }).addOnFailureListener(e -> value.setText(getFinishedCustomerCount(rn) + "/-"));
    }


    private boolean hasBtPrinterPermissions() {
        if (Build.VERSION.SDK_INT < 31) return true;
        return checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestBtPrinterPermissions() {
        if (Build.VERSION.SDK_INT >= 31) {
            requestPermissions(new String[]{
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
            }, REQ_BT);
        }
    }

    private void safeCancelDiscovery(BluetoothAdapter adapter) {
        if (adapter == null) return;
        try {
            if (Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
                adapter.cancelDiscovery();
            }
        } catch (SecurityException ignored) {
            // Android 12+ needs BLUETOOTH_SCAN for cancelDiscovery. Ignore safely if denied.
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_BT) {
            if (hasBtPrinterPermissions()) {
                toast("Bluetooth permission OK - test print නැවත press කරන්න");
            } else {
                toast("Bluetooth printer permission allow කරන්න");
            }
        }
    }

    private void printLatestQr() {

        if (qrPrintInProgress) {
            Toast.makeText(this,"Print already running",Toast.LENGTH_SHORT).show();
            return;
        }

        if (latestQrBitmap == null || latestQr == null) {
            generateQr();
        }


        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                    != PackageManager.PERMISSION_GRANTED ||
                    checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
                            != PackageManager.PERMISSION_GRANTED) {

                requestPermissions(
                        new String[]{
                                Manifest.permission.BLUETOOTH_CONNECT,
                                Manifest.permission.BLUETOOTH_SCAN
                        },
                        500
                );

                return;
            }
        }


        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) { toast("Bluetooth not supported"); return; }
        if (!adapter.isEnabled()) { toast("Bluetooth on කරන්න"); return; }
        Set<BluetoothDevice> bonded = adapter.getBondedDevices();
        if (bonded == null || bonded.isEmpty()) { toast("Paired printer එකක් නැහැ"); return; }
        BluetoothDevice saved = getSelectedPrinterDevice(bonded);
        if (saved != null) {
            qrPrintInProgress = true;
            new Thread(() -> sendPrint(saved)).start();
            return;
        }
        ArrayList<BluetoothDevice> devices = new ArrayList<>(bonded);
        String[] names = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) names[i] = devices.get(i).getName() + "\n" + devices.get(i).getAddress();
        new AlertDialog.Builder(this)
                .setTitle("Select Bluetooth Printer")
                .setItems(names, (dialog, which) -> {
                    saveSelectedPrinter(devices.get(which));
                    qrPrintInProgress = true;
                    new Thread(() -> sendPrint(devices.get(which))).start();
                })
                .show();
    }

    private void sendPrint(BluetoothDevice dev) {
        BluetoothSocket socket = null;
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            safeCancelDiscovery(adapter);
            socket = openPrinterSocket(dev);
            OutputStream os = socket.getOutputStream();

            // Use native ESC/POS QR commands instead of a large bitmap.
            // This avoids double/garbage printing on Xprinter 58mm SPP printers.
            printQrTicketNative(os);

            os.flush();
            try { Thread.sleep(300); } catch (InterruptedException ignored) {}

            printerConnected = true;
            runOnUiThread(() -> { updatePrinterStatusText(); toast("QR printed"); });
        } catch (Exception e) {
            printerConnected = false;
            runOnUiThread(() -> { updatePrinterStatusText(); toast("Print failed: " + e.getMessage()); });
        } finally {
            qrPrintInProgress = false;
            try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        }
    }

    private void printQrTicketNative(OutputStream os) throws IOException {
        if (latestQr == null) throw new IOException("QR not generated");

        os.write(new byte[]{0x1B, 0x40});       // Initialize printer
        os.write(new byte[]{0x1B, 0x61, 0x01}); // Center align
        os.write(new byte[]{0x1B, 0x45, 0x01}); // Bold on
        os.write("LAKSAKANDA TEA FACTORY\n".getBytes("UTF-8"));
        os.write(new byte[]{0x1B, 0x45, 0x00}); // Bold off
        os.write("\n".getBytes("UTF-8"));

        printNativeQr(os, latestQr.payload, 7);
        os.write("\n".getBytes("UTF-8"));

        os.write(new byte[]{0x1B, 0x45, 0x01});
        os.write(("Route: " + latestQr.routeNo + "\n").getBytes("UTF-8"));
        os.write(("Route Name: " + latestQr.routeName + "\n").getBytes("UTF-8"));
        os.write(("Collector: " + latestQr.collector + "\n").getBytes("UTF-8"));
        os.write(new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date()).getBytes("UTF-8"));
        os.write("\n".getBytes("UTF-8")); // exactly one line feed at the end
        os.write(new byte[]{0x1B, 0x45, 0x00});
    }

    private void printNativeQr(OutputStream os, String data, int size) throws IOException {
        byte[] bytes = data.getBytes("UTF-8");

        // QR model 2
        os.write(new byte[]{0x1D, 0x28, 0x6B, 0x04, 0x00, 0x31, 0x41, 0x32, 0x00});
        // QR module size: 1-16. 7 is clear on 58mm paper.
        os.write(new byte[]{0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x43, (byte) size});
        // Error correction M
        os.write(new byte[]{0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x45, 0x31});

        int len = bytes.length + 3;
        byte pL = (byte) (len & 0xff);
        byte pH = (byte) ((len >> 8) & 0xff);

        // Store QR data
        os.write(new byte[]{0x1D, 0x28, 0x6B, pL, pH, 0x31, 0x50, 0x30});
        os.write(bytes);
        // Print QR
        os.write(new byte[]{0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x51, 0x30});
    }

    private Bitmap createQrTicketBitmap() {
        // 58mm ESC/POS printer common printable width: 384 px.
        // This ticket contains ONLY the QR box content requested by the user:
        // factory title, QR, route details and date/time.
        int width = 384;
        int height = 500;
        Bitmap b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);

        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(Color.BLACK);
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        titlePaint.setTextSize(22);

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.BLACK);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        int cx = width / 2;
        int y = 34;

        // Single title only. No separate ROUTE LOGIN QR text.
        c.drawText("LAKSAKANDA TEA FACTORY", cx, y, titlePaint);

        int qrSize = 300;
        int qrTop = 54;
        Bitmap qr = Bitmap.createScaledBitmap(latestQrBitmap, qrSize, qrSize, false);
        c.drawBitmap(qr, (width - qrSize) / 2, qrTop, null);

        Bitmap logo = BitmapFactory.decodeResource(getResources(), getResources().getIdentifier("vinds_logo_blue_clean_no_border", "drawable", getPackageName()));
        if (logo != null) {
            Bitmap lg = Bitmap.createScaledBitmap(logo, 34, 25, true);
            Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
            white.setColor(Color.WHITE);
            c.drawRoundRect(cx - 22, qrTop + 134, cx + 22, qrTop + 168, 6, 6, white);
            c.drawBitmap(lg, cx - 17, qrTop + 139, null);
        }

        int detailsY = 382;
        textPaint.setTextSize(20);
        c.drawText("Route: " + latestQr.routeNo, cx, detailsY, textPaint);
        detailsY += 30;
        textPaint.setTextSize(18);
        c.drawText("Route Name: " + latestQr.routeName, cx, detailsY, textPaint);
        detailsY += 28;
        c.drawText("Collector: " + latestQr.collector, cx, detailsY, textPaint);
        detailsY += 32;
        textPaint.setTextSize(15);
        c.drawText(new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date()), cx, detailsY, textPaint);
        return b;
    }

    private void printBitmapBanded(OutputStream os, Bitmap src) throws IOException {
        // Bluetooth printers with small buffers can print garbage if one large image is sent.
        // This sends the ticket as small GS v 0 raster bands.
        Bitmap mono = ensurePrinterWidth(src, 384);
        int width = mono.getWidth();
        int height = mono.getHeight();
        int bytesPerRow = (width + 7) / 8;
        int bandHeight = 24; // safe for Xprinter/58mm Bluetooth buffer

        for (int yStart = 0; yStart < height; yStart += bandHeight) {
            int h = Math.min(bandHeight, height - yStart);
            os.write(new byte[]{
                    0x1D, 0x76, 0x30, 0x00,
                    (byte) (bytesPerRow & 0xff),
                    (byte) ((bytesPerRow >> 8) & 0xff),
                    (byte) (h & 0xff),
                    (byte) ((h >> 8) & 0xff)
            });

            byte[] rowData = new byte[bytesPerRow * h];
            int index = 0;
            for (int y = yStart; y < yStart + h; y++) {
                for (int xByte = 0; xByte < bytesPerRow; xByte++) {
                    int value = 0;
                    for (int bit = 0; bit < 8; bit++) {
                        int x = xByte * 8 + bit;
                        if (x < width) {
                            int pixel = mono.getPixel(x, y);
                            int avg = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3;
                            if (avg < 170) value |= (0x80 >> bit);
                        }
                    }
                    rowData[index++] = (byte) value;
                }
            }
            os.write(rowData);
            os.flush();
            try { Thread.sleep(18); } catch (InterruptedException ignored) {}
        }
    }

    private Bitmap ensurePrinterWidth(Bitmap src, int targetWidth) {
        if (src.getWidth() == targetWidth) return src;
        int newHeight = Math.max(1, Math.round(src.getHeight() * (targetWidth / (float) src.getWidth())));
        return Bitmap.createScaledBitmap(src, targetWidth, newHeight, false);
    }

    private void selectBackupFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION );
        startActivityForResult(intent, REQ_BACKUP_FOLDER);
    }

    private void backupQRData() {
        if (registeredQR.isEmpty()) { toast("Backup කරන්න QR data නැහැ"); return; }
        if (backupFolderUri == null) { toast("මුලින් Backup Location select කරන්න"); return; }
        try {
            JSONArray arr = new JSONArray(); for (RouteQR r : registeredQR) arr.put(r.toJson());
            JSONObject obj = new JSONObject(); obj.put("app", "LAKSAKANDA TEA FACTORY Owner Dashboard"); obj.put("type", "ROUTE_QR_BACKUP"); obj.put("createdAt", new Date().toString()); obj.put("registeredRoutes", arr);
            String name = "laksakanda_route_qr_backup_" + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date()) + ".json";
            Uri parentUri = DocumentsContract.buildDocumentUriUsingTree(backupFolderUri, DocumentsContract.getTreeDocumentId(backupFolderUri));
            Uri fileUri = DocumentsContract.createDocument(getContentResolver(), parentUri, "application/json", name);
            if (fileUri == null) throw new IOException("Cannot create file");
            try (OutputStream os = getContentResolver().openOutputStream(fileUri)) { os.write(obj.toString(2).getBytes("UTF-8")); }
            toast("Backup saved");
        } catch (Exception e) { toast("Backup failed: " + e.getMessage()); }
    }

    private void restoreQRData() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/json");
        startActivityForResult(i, REQ_RESTORE_FILE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_GOOGLE_SIGN_IN) {
            if (data != null) handleOwnerGoogleSignIn(data);
            else toast("Google Sign-In cancelled");
            return;
        }
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQ_BACKUP_FOLDER) {
            backupFolderUri = data.getData();
            final int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
            getContentResolver().takePersistableUriPermission(backupFolderUri, takeFlags);
            getPreferences(MODE_PRIVATE).edit().putString("backupFolderUri", backupFolderUri.toString()).apply();
            if (backupLocationText != null) backupLocationText.setText(getBackupLocationLabel());
            toast("Backup location selected");
            autoBackupRegisteredText();
            autoBackupTodayRouteData(true);
        } else if (requestCode == REQ_RESTORE_FILE) {
            try (InputStream is = getContentResolver().openInputStream(data.getData())) {
                String json = readAll(is); JSONObject obj = new JSONObject(json); JSONArray arr = obj.getJSONArray("registeredRoutes");
                registeredQR.clear(); for (int i = 0; i < arr.length(); i++) registeredQR.add(RouteQR.fromJson(arr.getJSONObject(i)));
                saveRegisteredQR(); autoBackupRegisteredText(); toast("Backup restored"); if (currentPage.equals("qr")) showQrPage(); else if (currentPage.equals("settings")) showSettings();
            } catch (Exception e) { toast("Restore failed"); }
        } else if (requestCode == REQ_EXPORT_QR_PDF) {
            saveAllRouteQrPdf(data.getData());
        } else if (requestCode == REQ_IMPORT_TEXT) {
            try (InputStream is = getContentResolver().openInputStream(data.getData())) {
                importRouteText(readAll(is));
            } catch (Exception e) { toast("Text import failed"); }
        } else if (requestCode == REQ_IMPORT_CUSTOMERS) {
            try (InputStream is = getContentResolver().openInputStream(data.getData())) {
                importCustomersText(readAll(is));
            } catch (Exception e) { toast("Customer text import failed"); }
        }
    }

    private String getBackupLocationLabel() {
        String saved = getPreferences(MODE_PRIVATE).getString("backupFolderUri", null);
        if (saved != null) backupFolderUri = Uri.parse(saved);
        updateConnectionStatusFlags();
        return backupFolderUri == null ? "Not selected" : "Selected: " + backupFolderUri.getLastPathSegment();
    }


    private void scheduleTodayRouteDataBackupDebounced() {
        if (backupFolderUri == null) return;
        if (routeDataBackupRunnable != null) handler.removeCallbacks(routeDataBackupRunnable);
        routeDataBackupRunnable = () -> autoBackupTodayRouteData(false);
        handler.postDelayed(routeDataBackupRunnable, 2500);
    }

    private void scheduleMidnightRouteDataBackup() {
        if (midnightBackupRunnable != null) handler.removeCallbacks(midnightBackupRunnable);
        long delay = millisUntilNextMidnight();
        midnightBackupRunnable = new Runnable() {
            @Override public void run() {
                autoBackupTodayRouteData(false);
                startFirestoreTodayLiveSync();
                handler.postDelayed(this, 24L * 60L * 60L * 1000L);
            }
        };
        handler.postDelayed(midnightBackupRunnable, delay);
    }

    private long millisUntilNextMidnight() {
        Calendar now = Calendar.getInstance();
        Calendar next = Calendar.getInstance();
        next.add(Calendar.DAY_OF_YEAR, 1);
        next.set(Calendar.HOUR_OF_DAY, 0);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 3);
        next.set(Calendar.MILLISECOND, 0);
        return Math.max(1000, next.getTimeInMillis() - now.getTimeInMillis());
    }

    private void autoBackupTodayRouteData(boolean showToast) {
        if (backupFolderUri == null) { if (showToast) toast("Backup Location select කරන්න"); return; }
        try {
            JSONObject obj = buildTodayRouteDataJson();
            Uri routeFolder = getOrCreateChildFolder(backupFolderUri, "Route Data");
            String fileName = "route_data_" + obj.optString("date", getPhoneDate()) + ".json";
            writeBytesToFolder(routeFolder, fileName, "application/json", obj.toString(2).getBytes("UTF-8"));
            localBackupConnected = true;
            updateConnectionStatusFlags();
            if (showToast) toast("Route Data backup saved");
        } catch (Exception e) {
            if (showToast) toast("Route Data backup failed: " + e.getMessage());
        }
    }

    private JSONObject buildTodayRouteDataJson() throws JSONException {
        JSONObject obj = new JSONObject();
        String date = activeRouteDataDate == null ? getPhoneDate() : activeRouteDataDate;
        obj.put("app", "LAKSAKANDA TEA FACTORY Owner Dashboard");
        obj.put("type", "ROUTE_DATA_DAILY_BACKUP");
        obj.put("date", date);
        obj.put("generatedAt", new SimpleDateFormat("yyyy-MM-dd h.mm a", Locale.US).format(new Date()).toLowerCase(Locale.US).replace("am","a.m").replace("pm","p.m"));
        JSONArray routes = new JSONArray();
        for (RouteLive r : liveRoutes) {
            JSONObject o = new JSONObject();
            o.put("routeNo", r.route);
            o.put("routeName", r.routeName);
            o.put("lastWeightKg", r.last);
            o.put("totalNetKg", r.total);
            o.put("lastCustomer", r.customer);
            o.put("lastUpdated", r.time);
            routes.put(o);
        }
        obj.put("routes", routes);
        JSONArray records = new JSONArray();
        for (RecordBackupItem item : todayRecordItems) records.put(item.toJson(date));
        obj.put("records", records);
        JSONArray chart = new JSONArray();
        for (CustomerChartPoint p : customerChartPoints) {
            JSONObject c = new JSONObject(); c.put("customerNo", p.customerNo); c.put("kg", p.kg); c.put("sortScore", p.sortScore); chart.put(c);
        }
        obj.put("customerChart", chart);
        return obj;
    }

    private Uri getOrCreateChildFolder(Uri parentTreeUri, String folderName) throws Exception {
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(parentTreeUri, DocumentsContract.getTreeDocumentId(parentTreeUri));
        try (Cursor c = getContentResolver().query(childrenUri, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null)) {
            if (c != null) {
                while (c.moveToNext()) {
                    String id = c.getString(0); String name = c.getString(1); String mime = c.getString(2);
                    if (folderName.equals(name) && DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                        return DocumentsContract.buildDocumentUriUsingTree(parentTreeUri, id);
                    }
                }
            }
        }
        Uri parentDoc = DocumentsContract.buildDocumentUriUsingTree(parentTreeUri, DocumentsContract.getTreeDocumentId(parentTreeUri));
        Uri folder = DocumentsContract.createDocument(getContentResolver(), parentDoc, DocumentsContract.Document.MIME_TYPE_DIR, folderName);
        if (folder == null) throw new IOException("Cannot create Route Data folder");
        return folder;
    }

    private Uri findChild(Uri folderUri, String displayName) throws Exception {
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(folderUri, DocumentsContract.getDocumentId(folderUri));
        try (Cursor c = getContentResolver().query(childrenUri, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (c != null) {
                while (c.moveToNext()) {
                    String id = c.getString(0); String name = c.getString(1);
                    if (displayName.equals(name)) return DocumentsContract.buildDocumentUriUsingTree(folderUri, id);
                }
            }
        }
        return null;
    }

    private void writeBytesToFolder(Uri folderUri, String fileName, String mime, byte[] bytes) throws Exception {
        Uri existing = findChild(folderUri, fileName);
        Uri fileUri = existing;
        if (fileUri == null) fileUri = DocumentsContract.createDocument(getContentResolver(), folderUri, mime, fileName);
        if (fileUri == null) throw new IOException("Cannot create file");
        try (OutputStream os = getContentResolver().openOutputStream(fileUri, "wt")) { os.write(bytes); }
    }

    private ArrayList<JSONObject> readRouteDataBackups(String from, String to) throws Exception {
        ArrayList<JSONObject> result = new ArrayList<>();
        Uri routeFolder = getOrCreateChildFolder(backupFolderUri, "Route Data");
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(routeFolder, DocumentsContract.getDocumentId(routeFolder));
        try (Cursor c = getContentResolver().query(childrenUri, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (c != null) {
                while (c.moveToNext()) {
                    String id = c.getString(0); String name = c.getString(1);
                    if (name == null || !name.startsWith("route_data_") || !name.endsWith(".json")) continue;
                    String date = name.substring("route_data_".length(), name.length() - 5);
                    if (date.compareTo(from) < 0 || date.compareTo(to) > 0) continue;
                    Uri file = DocumentsContract.buildDocumentUriUsingTree(routeFolder, id);
                    try (InputStream is = getContentResolver().openInputStream(file)) { result.add(new JSONObject(readAll(is))); }
                }
            }
        }
        Collections.sort(result, (a,b) -> a.optString("date", "").compareTo(b.optString("date", "")));
        return result;
    }

    private void exportOldDataExcel() {
        if (backupFolderUri == null) { toast("Backup Location select කරන්න"); return; }
        String from = oldFromInput == null ? dateOffset(-6) : oldFromInput.getText().toString().trim();
        String to = oldToInput == null ? getPhoneDate() : oldToInput.getText().toString().trim();
        String routeFilter = oldRouteInput == null ? "" : normalizeRouteNo(oldRouteInput.getText().toString());
        try {
            ArrayList<JSONObject> days = readRouteDataBackups(from, to);
            StringBuilder html = new StringBuilder();
            html.append("<html><head><meta charset='UTF-8'><style>");
            html.append("body{font-family:Arial;} .title{background:#003b2f;color:#fff;font-size:20px;font-weight:bold;text-align:center;} .sub{background:#dff5ec;font-weight:bold;} th{background:#004d40;color:white;} td,th{border:1px solid #006b54;padding:6px;} .total{background:#004d40;color:white;font-weight:bold;} table{border-collapse:collapse;} ");
            html.append("</style></head><body>");
            html.append("<table><tr><td class='title' colspan='9'>LAKSAKANDA TEA FACTORY - ROUTE REPORT</td></tr>");
            html.append("<tr><td class='sub' colspan='9'>From: ").append(from).append(" &nbsp;&nbsp; To: ").append(to)
                    .append(routeFilter.isEmpty()?"":" &nbsp;&nbsp; Route: "+routeFilter).append("</td></tr>");
            html.append("<tr><th>Date</th><th>Time</th><th>Route No</th><th>Route Name</th><th>Collector</th><th>Customer No</th><th>Customer Name</th><th>Gross Kg</th><th>Net Kg</th></tr>");
            HashMap<String,Integer> routeTotals = new HashMap<>();
            int grandGross=0, grandNet=0, rowCount=0;
            for (JSONObject day : days) {
                String date = day.optString("date", "-");
                JSONArray records = day.optJSONArray("records");
                if (records == null) continue;
                for (int i=0;i<records.length();i++) {
                    JSONObject r = records.optJSONObject(i); if (r == null) continue;
                    String routeNo = r.optString("routeNo", "-");
                    if (!routeFilter.isEmpty() && !normalizeRouteNo(routeNo).equals(routeFilter)) continue;
                    int gross = r.optInt("grossKg", 0); int net = r.optInt("netKg", 0);
                    grandGross += gross; grandNet += net; rowCount++;
                    routeTotals.put(routeNo, routeTotals.containsKey(routeNo) ? routeTotals.get(routeNo) + net : net);
                    html.append("<tr><td>").append(date).append("</td><td>").append(formatDisplayTime(r.optString("time", ""))).append("</td><td>").append(routeNo).append("</td><td>").append(r.optString("routeName", "")).append("</td><td>").append(r.optString("collector", "")).append("</td><td>").append(r.optString("customerNo", "")).append("</td><td>").append(r.optString("customerName", "")).append("</td><td>").append(gross).append("</td><td>").append(net).append("</td></tr>");
                }
            }
            html.append("<tr class='total'><td colspan='7'>TOTAL (Records: ").append(rowCount).append(")</td><td>").append(grandGross).append("</td><td>").append(grandNet).append("</td></tr>");
            html.append("</table><br><table><tr><th>Route No</th><th>Total Net Kg</th></tr>");
            ArrayList<String> keys = new ArrayList<>(routeTotals.keySet()); Collections.sort(keys, (a,b) -> safeRouteInt(a)-safeRouteInt(b));
            for (String k : keys) html.append("<tr><td>").append(k).append("</td><td>").append(routeTotals.get(k)).append("</td></tr>");
            html.append("</table></body></html>");
            Uri routeFolder = getOrCreateChildFolder(backupFolderUri, "Route Data");
            String name = "route_report_" + (routeFilter.isEmpty()?"all":("route_"+routeFilter)) + "_" + from + "_to_" + to + ".xls";
            Uri existing = findChild(routeFolder, name);
            Uri fileUri = existing == null ? DocumentsContract.createDocument(getContentResolver(), routeFolder, "application/vnd.ms-excel", name) : existing;
            if (fileUri == null) throw new IOException("Cannot create excel file");
            try (OutputStream os = getContentResolver().openOutputStream(fileUri, "wt")) { os.write(html.toString().getBytes("UTF-8")); }
            showExportDoneDialog(fileUri, name);
        } catch (Exception e) { toast("Excel failed: " + e.getMessage()); }
    }

    private void showExportDoneDialog(Uri fileUri, String fileName) {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(16),dp(16),dp(16),dp(16));
        box.setBackground(panelBg(dp(20), Color.argb(248,7,22,45), Color.argb(252,2,8,20), C_GREEN));
        d.setContentView(box);
        TextView title = tv("Excel report download වුණා", 19, true, C_GREEN); title.setGravity(Gravity.CENTER); box.addView(title, lp(-1,-2,0,0,0,dp(10)));
        TextView msg = tv(fileName, 13, true, C_TEXT); msg.setGravity(Gravity.CENTER); box.addView(msg, lp(-1,-2,0,0,0,dp(14)));
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); box.addView(row, lp(-1,-2));
        Button open = actionButton("OPEN", C_CYAN); open.setOnClickListener(v -> { d.dismiss(); openFileUri(fileUri, "application/vnd.ms-excel"); });
        Button loc = actionButton("LOCATION", C_GOLD); loc.setOnClickListener(v -> { toast("Backup Location → Route Data folder බලන්න"); });
        row.addView(open, new LinearLayout.LayoutParams(0, dp(52), 1)); Space sp = new Space(this); row.addView(sp, new LinearLayout.LayoutParams(dp(8), 1)); row.addView(loc, new LinearLayout.LayoutParams(0, dp(52), 1));
        d.show(); Window win=d.getWindow(); if(win!=null){win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels*.90), -2);}    
    }

    private void openFileUri(Uri fileUri, String mime) {
        try { Intent i = new Intent(Intent.ACTION_VIEW); i.setDataAndType(fileUri, mime); i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); startActivity(Intent.createChooser(i, "Open report")); }
        catch (Exception e) { toast("Open app not found. Location button බලන්න."); }
    }

    private void showSmallRouteNumberInputDialog(EditText target) {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(16),dp(16),dp(16),dp(16));
        box.setBackground(panelBg(dp(20), Color.argb(248,7,22,45), Color.argb(252,2,8,20), C_CYAN)); d.setContentView(box);
        TextView input = tv(target.getText()==null?"":target.getText().toString(), 24, true, C_TEXT); input.setGravity(Gravity.CENTER); input.setBackground(outlineBg(dp(14), Color.argb(22,0,217,255), C_CYAN)); box.addView(input, lp(-1, dp(58),0,0,0,dp(8)));
        final StringBuilder typed = new StringBuilder(input.getText().toString());
        GridLayout keys = new GridLayout(this); keys.setColumnCount(3); box.addView(keys, lp(-1,-2));
        String[] labs={"1","2","3","4","5","6","7","8","9","CLEAR","0","ENTER"};
        for(String lab:labs){ TextView k=tv(lab, lab.length()>1?13:22, true, C_TEXT); k.setGravity(Gravity.CENTER); k.setBackground(panelBg(dp(12),Color.argb(235,9,32,58),Color.argb(245,2,8,20), lab.equals("ENTER")?C_GREEN:C_CYAN)); GridLayout.LayoutParams gp=new GridLayout.LayoutParams(); gp.width=0; gp.height=dp(52); gp.columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f); gp.setMargins(dp(4),dp(4),dp(4),dp(4)); keys.addView(k,gp); k.setOnClickListener(v->{String t=((TextView)v).getText().toString(); if("CLEAR".equals(t)){typed.setLength(0); input.setText(""); return;} if("ENTER".equals(t)){target.setText(typed.toString()); d.dismiss(); return;} if(typed.length()<4){typed.append(t); input.setText(typed.toString());}}); }
        d.show(); Window win=d.getWindow(); if(win!=null){win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels*.90), -2);}    
    }

    private void showMonthlyRouteDetailsDialog() {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(14),dp(14),dp(14),dp(14));
        box.setBackground(panelBg(dp(20), Color.argb(248,7,22,45), Color.argb(252,2,8,20), C_GOLD)); d.setContentView(box);
        TextView title = tv("Monthly Route Details", 20, true, C_GOLD); title.setGravity(Gravity.CENTER); box.addView(title, lp(-1,-2,0,0,0,dp(10)));
        EditText route = field(box, "Route Number", oldRouteInput==null?"":oldRouteInput.getText().toString()); route.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); route.setShowSoftInputOnFocus(false); route.setOnClickListener(v -> showSmallRouteNumberInputDialog(route));
        LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); ScrollView sv=new ScrollView(this); sv.addView(list); box.addView(sv, lp(-1, dp(430),0,dp(8),0,dp(8)));
        Button load = actionButton("LOAD DETAILS", C_GREEN); box.addView(load, lp(-1, dp(50),0,0,0,dp(8)));
        Button close = actionButton("CLOSE", C_RED); close.setOnClickListener(v -> d.dismiss()); box.addView(close, lp(-1, dp(48)));
        load.setOnClickListener(v -> { oldDetailsPage=0; loadMonthlyDetailsToList(route.getText().toString(), list); });
        d.show(); Window win=d.getWindow(); if(win!=null){win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels*.96), -2);}    
    }

    private void loadMonthlyDetailsToList(String routeNo, LinearLayout list) {
        list.removeAllViews(); oldDetailsRecords.clear();
        if (backupFolderUri == null) { list.addView(tv("Backup Location select කරන්න", 13, true, C_RED)); return; }
        String rn = normalizeRouteNo(routeNo); if (rn.isEmpty()) { list.addView(tv("Route number දාන්න", 13, true, C_RED)); return; }
        try {
            ArrayList<JSONObject> days = readRouteDataBackups(monthStart(0), monthEnd(0));
            for (JSONObject day: days) { String date=day.optString("date",""); JSONArray records=day.optJSONArray("records"); if(records==null)continue; for(int i=0;i<records.length();i++){JSONObject r=records.optJSONObject(i); if(r==null)continue; if(!normalizeRouteNo(r.optString("routeNo","")).equals(rn))continue; RecordBackupItem item=new RecordBackupItem(r.optString("routeNo",rn), r.optString("routeName",""), r.optString("collector",""), r.optString("recordId",""), r.optString("customerNo",""), r.optString("customerName",""), date+" • "+formatDisplayTime(r.optString("time","")), r.optInt("grossKg",0), r.optInt("netKg",0), r.optInt("waterDeductionKg",0), r.optInt("bagDeductionKg",0), r.optInt("deductionKg",0), 0); oldDetailsRecords.add(item); }}
            renderMonthlyDetailsPage(list);
        } catch(Exception e){ list.addView(tv("Load failed: "+e.getMessage(), 13, true, C_RED)); }
    }

    private void renderMonthlyDetailsPage(LinearLayout list) {
        list.removeAllViews(); int pageSize=20; int totalPages=Math.max(1,(oldDetailsRecords.size()+pageSize-1)/pageSize); if(oldDetailsPage>=totalPages)oldDetailsPage=totalPages-1; int start=oldDetailsPage*pageSize, end=Math.min(start+pageSize,oldDetailsRecords.size());
        list.addView(tv("Records: "+oldDetailsRecords.size()+" | Page "+(oldDetailsPage+1)+"/"+totalPages, 13, true, C_CYAN));
        for(int i=start;i<end;i++){RecordBackupItem r=oldDetailsRecords.get(i); LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.VERTICAL); row.setPadding(dp(10),dp(8),dp(10),dp(8)); row.setBackground(outlineBg(dp(12), Color.argb(18,0,217,255), Color.argb(45,0,217,255))); list.addView(row, lp(-1,-2,0,dp(5),0,dp(5))); row.addView(tv(r.time, 10, true, C_MUTED)); row.addView(tv("Customer: "+r.customerNo+" - "+r.customerName, 13, true, C_TEXT)); row.addView(tv("Gross: "+r.grossKg+" kg   Net: "+r.netKg+" kg", 13, true, C_GREEN));}
        LinearLayout nav=new LinearLayout(this); nav.setGravity(Gravity.CENTER); Button prev=actionButton("PREV", C_PURPLE); Button next=actionButton("NEXT", C_GOLD); prev.setOnClickListener(v->{if(oldDetailsPage>0){oldDetailsPage--; renderMonthlyDetailsPage(list);}}); next.setOnClickListener(v->{if(oldDetailsPage<totalPages-1){oldDetailsPage++; renderMonthlyDetailsPage(list);}}); nav.addView(prev,new LinearLayout.LayoutParams(0,dp(46),1)); Space sp=new Space(this); nav.addView(sp,new LinearLayout.LayoutParams(dp(8),1)); nav.addView(next,new LinearLayout.LayoutParams(0,dp(46),1)); list.addView(nav, lp(-1,-2,0,dp(8),0,dp(8)));
    }




    private void loadPrinterSettings() {
        selectedPrinterAddress = getPreferences(MODE_PRIVATE).getString("printerAddress", null);
        selectedPrinterName = getPreferences(MODE_PRIVATE).getString("printerName", null);
    }

    private String getPrinterLabel() {
        if (selectedPrinterAddress == null) return "Printer not selected";
        return "Selected: " + (selectedPrinterName == null ? "Bluetooth Printer" : selectedPrinterName) + "\n" + selectedPrinterAddress;
    }

    @SuppressLint("MissingPermission")
    private void saveSelectedPrinter(BluetoothDevice device) {
        if (device == null) return;
        selectedPrinterAddress = device.getAddress();
        selectedPrinterName = device.getName();
        getPreferences(MODE_PRIVATE).edit()
                .putString("printerAddress", selectedPrinterAddress)
                .putString("printerName", selectedPrinterName == null ? "Bluetooth Printer" : selectedPrinterName)
                .apply();
        printerConnected = false;
        updatePrinterStatusText();
        checkSelectedPrinterNow(false);
        toast("Printer selected - Test Print press කරන්න");
    }

    private BluetoothDevice getSelectedPrinterDevice(Set<BluetoothDevice> bonded) {
        if (selectedPrinterAddress == null || bonded == null) return null;
        for (BluetoothDevice d : bonded) {
            if (selectedPrinterAddress.equalsIgnoreCase(d.getAddress())) return d;
        }
        return null;
    }

    @SuppressLint("MissingPermission")
    private void selectPrinterDevice() {
        if (!hasBtPrinterPermissions()) {
            requestBtPrinterPermissions();
            return;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) { toast("Bluetooth not supported"); return; }
        if (!adapter.isEnabled()) { toast("Bluetooth on කරන්න"); return; }
        Set<BluetoothDevice> bonded = adapter.getBondedDevices();
        if (bonded == null || bonded.isEmpty()) { toast("Paired printer එකක් නැහැ"); return; }
        ArrayList<BluetoothDevice> devices = new ArrayList<>(bonded);
        String[] names = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) names[i] = devices.get(i).getName() + "\n" + devices.get(i).getAddress();
        new AlertDialog.Builder(this).setTitle("Select Bluetooth Printer")
                .setItems(names, (dialog, which) -> saveSelectedPrinter(devices.get(which))).show();
    }

    private void startPrinterStatusMonitor() {
        printerHandler.postDelayed(new Runnable() {
            @Override public void run() {
                printerBlinkOn = !printerBlinkOn;
                updatePrinterStatusText();
                printerHandler.postDelayed(this, 900);
            }
        }, 500);
        printerHandler.postDelayed(new Runnable() {
            @Override public void run() {
                checkSelectedPrinterNow(false);
                printerHandler.postDelayed(this, 15000);
            }
        }, 1200);
    }

    @SuppressLint("MissingPermission")
    private BluetoothSocket openPrinterSocket(BluetoothDevice dev) throws IOException {
        IOException last = null;

        try {
            BluetoothSocket socket = dev.createInsecureRfcommSocketToServiceRecord(SPP_UUID);
            socket.connect();
            return socket;
        } catch (IOException e) {
            last = e;
        }

        try {
            BluetoothSocket socket = dev.createRfcommSocketToServiceRecord(SPP_UUID);
            socket.connect();
            return socket;
        } catch (IOException e) {
            last = e;
        }

        try {
            java.lang.reflect.Method m = dev.getClass().getMethod("createRfcommSocket", int.class);
            BluetoothSocket socket = (BluetoothSocket) m.invoke(dev, 1);
            socket.connect();
            return socket;
        } catch (Exception e) {
            if (e instanceof IOException) last = (IOException) e;
            else last = new IOException(e.getMessage());
        }

        throw last == null ? new IOException("Printer connection failed") : last;
    }

    @SuppressLint("MissingPermission")
    private void testSelectedPrinterPrint() {
        if (!hasBtPrinterPermissions()) {
            requestBtPrinterPermissions();
            return;
        }

        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) { toast("Bluetooth not supported"); return; }
        if (!adapter.isEnabled()) { toast("Bluetooth on කරන්න"); return; }
        if (selectedPrinterAddress == null) { toast("මුලින් printer එක select කරන්න"); return; }

        BluetoothDevice dev = getSelectedPrinterDevice(adapter.getBondedDevices());
        if (dev == null) { toast("Selected printer paired list එකේ නැහැ"); return; }

        new Thread(() -> {
            BluetoothSocket socket = null;
            try {
                safeCancelDiscovery(adapter);
                socket = openPrinterSocket(dev);
                OutputStream os = socket.getOutputStream();
                os.write(new byte[]{0x1B, 0x40});
                os.write(new byte[]{0x1B, 0x61, 0x01});
                os.write("LAKSAKANDA TEA FACTORY\n".getBytes("UTF-8"));
                os.write("OWNER APP PRINTER TEST\n".getBytes("UTF-8"));
                os.write(new SimpleDateFormat("yyyy-MM-dd h.mm a", Locale.US).format(new Date()).toLowerCase(Locale.US).replace("am","a.m").replace("pm","p.m").getBytes("UTF-8"));
                os.write("\n\n\n".getBytes("UTF-8"));
                os.flush();
                runOnUiThread(() -> {
                    printerConnected = true;
                    updatePrinterStatusText();
                    toast("Test print sent");
                    if (currentPage.equals("settings")) showSettings();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    printerConnected = false;
                    updatePrinterStatusText();
                    toast("Test print failed: " + e.getMessage());
                    if (currentPage.equals("settings")) showSettings();
                });
            } finally {
                try { if (socket != null) socket.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    @SuppressLint("MissingPermission")
    private void checkSelectedPrinterNow(boolean showToast) {
        new Thread(() -> {
            boolean ok = false;
            String msg = "Printer disconnected";
            try {
                if (!hasBtPrinterPermissions()) {
                    msg = "Bluetooth printer permission required";
                } else {
                    BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
                    if (adapter != null && adapter.isEnabled() && selectedPrinterAddress != null) {
                        BluetoothDevice dev = getSelectedPrinterDevice(adapter.getBondedDevices());
                        if (dev != null) {
                            BluetoothSocket socket = null;
                            try {
                                safeCancelDiscovery(adapter);
                                socket = openPrinterSocket(dev);
                                ok = true;
                                msg = "Printer connected";
                            } finally {
                                try { if (socket != null) socket.close(); } catch (Exception ignored) {}
                            }
                        }
                    }
                }
            } catch (Exception e) {
                ok = false;
            }
            boolean finalOk = ok; String finalMsg = msg;
            runOnUiThread(() -> {
                printerConnected = finalOk;
                updatePrinterStatusText();
                if (showToast) toast(finalMsg);
                if (currentPage.equals("settings")) { /* status text updates next open */ }
            });
        }).start();
    }

    private void updatePrinterStatusText() {
        if (printerStatusText == null) return;
        int color = printerConnected ? C_GREEN : C_RED;
        printerStatusText.setSingleLine(true);
        printerStatusText.setEllipsize(TextUtils.TruncateAt.END);
        printerStatusText.setText("● " + (printerConnected ? "PRINTER CONNECTED" : "PRINTER DISCONNECTED"));
        printerStatusText.setTextColor(color);
        printerStatusText.setShadowLayer(0, 0, 0, Color.TRANSPARENT);
    }

    private void importRouteTextFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/*");
        startActivityForResult(i, REQ_IMPORT_TEXT);
    }

    private void importCustomerTextFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/*");
        startActivityForResult(i, REQ_IMPORT_CUSTOMERS);
    }

    private void importRouteText(String text) {
        int count = 0;
        String[] lines = text.split("\r?\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            line = line.replace("|", ",").replace("\t", ",");
            String[] parts = line.split(",");
            if (parts.length < 3) parts = line.split("-");
            if (parts.length < 3) continue;
            String no = parts[0].trim().replaceAll("[^0-9]", "");
            String name = parts[1].trim();
            String collector = parts[2].trim();
            if (no.isEmpty() || name.isEmpty() || collector.isEmpty()) continue;
            try {
                String payload = "Laksakanda|" + no + "|" + name + "|" + collector;
                RouteQR routeItem = new RouteQR(no, name, collector, payload);
                upsertRegistered(routeItem);
                syncRouteQrToFirestore(routeItem);
                count++;
            } catch(Exception ignored) {}
        }
        saveRegisteredQR();
        autoBackupRegisteredText();
        renderRegisteredList();
        toast("Imported routes: " + count);
    }


    private String normalizeRouteNo(String value) {
        if (value == null) return "";
        String digits = value.trim().replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return value.trim();
        try { return String.valueOf(Integer.parseInt(digits)); } catch (Exception e) { return digits; }
    }

    private String normalizeCustomerNo(String value) {
        if (value == null) return "";
        String digits = value.trim().replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return value.trim();
        try { return String.valueOf(Integer.parseInt(digits)); } catch (Exception e) { return digits; }
    }

    private String normalizeOptional(String value) {
        if (value == null) return "-";
        String s = value.trim();
        return s.isEmpty() || s.equals("-") ? "-" : s;
    }

    private String customerDocId(String routeNo, String customerNo) {
        return "R" + normalizeRouteNo(routeNo) + "-CUST-" + normalizeCustomerNo(customerNo);
    }



    private void uploadRegisteredRoutesToFirestore() {
        if (registeredQR.isEmpty()) {
            toast("Registered routes නැහැ");
            return;
        }
        for (RouteQR r : registeredQR) syncRouteQrToFirestore(r);
        toast("Registered routes Firebase වෙත යැව්වා: " + registeredQR.size());
    }

    private void importCustomersText(String text) {
        int count = 0;
        int skipped = 0;
        try {
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            WriteBatch batch = db.batch();
            int batchCount = 0;

            String[] lines = text.split("\r?\n");
            for (String raw : lines) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                line = line.replace("|", ",").replace("\t", ",").replace(";", ",");
                String[] parts = line.split(",", -1);
                if (parts.length < 6) {
                    skipped++;
                    continue;
                }

                String customerNo = normalizeCustomerNo(parts[0]);
                String customerName = parts[1].trim();
                String phone = normalizeOptional(parts[2]);
                String address = normalizeOptional(parts[3]);
                String routeNo = normalizeRouteNo(parts[4]);
                String routeName = parts[5].trim();

                if (customerNo.isEmpty() || customerName.isEmpty() || routeNo.isEmpty()) {
                    skipped++;
                    continue;
                }

                String docId = customerDocId(routeNo, customerNo);

                HashMap<String,Object> data = new HashMap<>();
                data.put("customerNo", customerNo);
                data.put("customerNumber", customerNo);
                data.put("name", customerName);
                data.put("customerName", customerName);
                data.put("phone", phone);
                data.put("address", address);
                data.put("route", routeNo + " - " + routeName);
                data.put("routeNumber", routeNo);
                data.put("routeName", routeName);
                data.put("isActive", true);
                data.put("factoryId", FIRESTORE_FACTORY_ID);
                data.put("updatedAt", System.currentTimeMillis());

                batch.set(db.collection(FIRESTORE_FACTORIES)
                        .document(FIRESTORE_FACTORY_ID)
                        .collection("customers")
                        .document(docId), data);

                batch.set(db.collection(FIRESTORE_FACTORIES)
                        .document(FIRESTORE_FACTORY_ID)
                        .collection("routeCustomers")
                        .document(routeNo)
                        .collection("customers")
                        .document(docId), data);

                batchCount += 2;
                count++;

                if (batchCount >= 400) {
                    batch.commit();
                    batch = db.batch();
                    batchCount = 0;
                }
            }

            if (batchCount > 0) batch.commit();

        } catch (Exception e) {
            toast("Customer import error: " + e.getMessage());
            return;
        }
        toast("Customers Firebase import: " + count + (skipped > 0 ? " | skipped: " + skipped : ""));
    }

    private void listenNewCustomerRequestsCount() {
        try {
            if (newCustomerRequestsListener != null) {
                newCustomerRequestsListener.remove();
                newCustomerRequestsListener = null;
            }
            newCustomerRequestsListener = FirebaseFirestore.getInstance()
                    .collection(FIRESTORE_FACTORIES)
                    .document(FIRESTORE_FACTORY_ID)
                    .collection("newCustomerRequests")
                    .whereEqualTo("status", "pending")
                    .addSnapshotListener((snap, e) -> {
                        if (snap != null) {
                            newCustomerPendingCount = snap.size();
                            runOnUiThread(this::renderNav);
                        }
                    });
        } catch (Exception ignored) {}
    }

    private void loadNewCustomerRequests() {
        if (newCustomerRequestList == null) return;
        newCustomerRequestList.removeAllViews();
        FirebaseFirestore.getInstance()
                .collection(FIRESTORE_FACTORIES)
                .document(FIRESTORE_FACTORY_ID)
                .collection("newCustomerRequests")
                .whereEqualTo("status", "pending")
                .get()
                .addOnSuccessListener(q -> {
                    if (newCustomerRequestList == null) return;
                    newCustomerRequestList.removeAllViews();
                    if (q.isEmpty()) {
                        newCustomerRequestList.addView(tv("Pending new customers නැහැ", 12, true, C_MUTED));
                        return;
                    }
                    for (DocumentSnapshot d : q.getDocuments()) addNewCustomerRequestRow(d);
                })
                .addOnFailureListener(e -> {
                    if (newCustomerRequestList != null) newCustomerRequestList.addView(tv("Load failed: " + e.getMessage(), 12, true, C_RED));
                });
    }

    private void addNewCustomerRequestRow(DocumentSnapshot d) {
        String id = d.getId();
        String name = docString(d, "name", docString(d, "customerName", "-"));
        String phone = docString(d, "phone", "-");
        String address = docString(d, "address", "");
        String routeNo = normalizeRouteNo(docString(d, "routeNumber", ""));
        String routeName = docString(d, "routeName", "");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(outlineBg(dp(14), Color.argb(18, 255, 122, 24), Color.argb(55, 255, 122, 24)));
        raise(row, 5);
        row.addView(tv(name, 15, true, C_TEXT));
        row.addView(tv("Route: " + routeNo + " - " + routeName + " | Phone: " + phone, 12, true, C_MUTED));
        if (!address.trim().isEmpty() && !address.equals("-")) row.addView(tv("Address: " + address, 11, true, C_MUTED));
        row.setOnClickListener(v -> showApproveNewCustomerDialog(id, name, phone, address, routeNo, routeName));
        newCustomerRequestList.addView(row, lp(-1, -2, 0, dp(4), 0, dp(6)));
    }

    private void showApproveNewCustomerDialog(String requestId, String name, String phone, String address, String routeNo, String routeName) {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(panelBg(dp(18), Color.argb(245, 7, 22, 45), Color.argb(250, 2, 8, 20), Color.rgb(255, 122, 24)));
        d.setContentView(box);
        
        // Header with Delete Button
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(header, lp(-1, -2, 0, 0, 0, dp(10)));
        
        TextView title = tv("Approve New Customer", 20, true, Color.rgb(255, 180, 70));
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        
        Button delBtn = actionButton("✕ Remove", C_RED);
        delBtn.setTextSize(10);
        delBtn.setOnClickListener(v -> confirmDeleteNewCustomerRequest(requestId, name, d));
        header.addView(delBtn, new LinearLayout.LayoutParams(dp(85), dp(36)));

        box.addView(tv("Name: " + name, 14, true, C_TEXT));
        box.addView(tv("Route: " + routeNo + " - " + routeName, 12, true, C_MUTED));
        
        EditText no = field(box, "Customer Number", "");
        no.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        
        // Auto-fill next number logic
        findNextCustomerNumber(routeNo, no);

        Button save = actionButton("Save to Route Customer List", C_GREEN);
        save.setOnClickListener(v -> {
            String customerNo = no.getText() == null ? "" : no.getText().toString().trim();
            if (customerNo.isEmpty()) { toast("Customer number දාන්න"); return; }
            checkDuplicateThenApprove(requestId, customerNo, name, phone, address, routeNo, routeName, d);
        });
        box.addView(save, lp(-1, dp(54), 0, dp(8), 0, dp(8)));
        
        Button cancel = actionButton("Cancel", C_RED);
        cancel.setOnClickListener(v -> d.dismiss());
        box.addView(cancel, lp(-1, dp(50)));
        
        d.show();
        Window win = d.getWindow();
        if (win != null) { win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .92), -2); }
    }

    private void findNextCustomerNumber(String routeNo, EditText input) {
        FirebaseFirestore.getInstance().collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID)
                .collection("routeCustomers").document(routeNo).collection("customers")
                .get()
                .addOnSuccessListener(q -> {
                    int max = 0;
                    for (DocumentSnapshot d : q.getDocuments()) {
                        int val = customerSortValue(docString(d, "customerNo", "0"));
                        if (val != Integer.MAX_VALUE && val > max) max = val;
                    }
                    input.setText(String.valueOf(max + 1));
                });
    }

    private void confirmDeleteNewCustomerRequest(String requestId, String name, Dialog parentDialog) {
        new AlertDialog.Builder(this)
                .setTitle("ඉවත් කරන්නද?")
                .setMessage(name + " ගේ ලියාපදිංචි වීමේ ඉල්ලීම ලැයිස්තුවෙන් ඉවත් කරන්නද?")
                .setPositiveButton("ඔව්, ඉවත් කරන්න", (dialog, which) -> {
                    FirebaseFirestore.getInstance()
                            .collection(FIRESTORE_FACTORIES)
                            .document(FIRESTORE_FACTORY_ID)
                            .collection("newCustomerRequests")
                            .document(requestId)
                            .delete()
                            .addOnSuccessListener(v -> {
                                toast("ඉල්ලීම ඉවත් කළා");
                                parentDialog.dismiss();
                                loadNewCustomerRequests();
                            });
                })
                .setNegativeButton("එපා", null)
                .show();
    }


    private void checkDuplicateThenApprove(String requestId, String customerNo, String name, String phone, String address, String routeNo, String routeName, Dialog dialog) {
        String cleanNo = normalizeCustomerNo(customerNo);
        String cleanRoute = normalizeRouteNo(routeNo);
        String docId = customerDocId(cleanRoute, cleanNo);
        FirebaseFirestore.getInstance()
                .collection(FIRESTORE_FACTORIES)
                .document(FIRESTORE_FACTORY_ID)
                .collection("routeCustomers")
                .document(cleanRoute)
                .collection("customers")
                .document(docId)
                .get()
                .addOnSuccessListener(existing -> {
                    if (existing.exists()) {
                        showDuplicateCustomerWarning(cleanRoute, cleanNo);
                    } else {
                        approveNewCustomer(requestId, customerNo, name, phone, address, routeNo, routeName, dialog);
                    }
                })
                .addOnFailureListener(e -> toast("Check failed: " + e.getMessage()));
    }

    private void showDuplicateCustomerWarning(String routeNo, String customerNo) {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setBackground(panelBg(dp(22), Color.argb(250, 70, 10, 10), Color.argb(252, 20, 2, 2), C_RED));
        d.setContentView(box);
        TextView title = tv("Customer Number එක දැනටමත් තියෙනවා", 19, true, Color.WHITE);
        title.setGravity(Gravity.CENTER);
        box.addView(title, lp(-1, -2, 0, 0, 0, dp(10)));
        TextView msg = tv("Route " + routeNo + " තුළ Customer No " + customerNo + " දැනටමත් register වී ඇත. වෙනත් number එකක් දාන්න.", 14, true, Color.rgb(255, 225, 225));
        msg.setGravity(Gravity.CENTER);
        msg.setLineSpacing(0, 1.15f);
        box.addView(msg, lp(-1, -2, 0, 0, 0, dp(14)));
        Button ok = actionButton("OK", C_CYAN);
        ok.setOnClickListener(v -> d.dismiss());
        box.addView(ok, lp(-1, dp(52)));
        d.show();
        Window win = d.getWindow();
        if (win != null) { win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .90), -2); }
    }

    private void approveNewCustomer(String requestId, String customerNo, String name, String phone, String address, String routeNo, String routeName, Dialog dialog) {
        String cleanNo = normalizeCustomerNo(customerNo);
        String cleanRoute = normalizeRouteNo(routeNo);
        String docId = customerDocId(cleanRoute, cleanNo);
        String routeLabel = cleanRoute + " - " + routeName;
        HashMap<String,Object> data = new HashMap<>();
        data.put("customerNo", cleanNo);
        data.put("customerNumber", cleanNo);
        data.put("name", name);
        data.put("customerName", name);
        data.put("phone", phone == null || phone.trim().isEmpty() ? "-" : phone);
        data.put("address", address == null ? "" : address);
        data.put("route", routeLabel);
        data.put("routeNumber", cleanRoute);
        data.put("routeName", routeName);
        data.put("isActive", true);
        data.put("factoryId", FIRESTORE_FACTORY_ID);
        data.put("updatedAt", System.currentTimeMillis());

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID)
                .collection("customers").document(docId).set(data);
        db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID)
                .collection("routeCustomers").document(cleanRoute).collection("customers").document(docId).set(data)
                .addOnSuccessListener(v -> {
                    db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID)
                            .collection("newCustomerRequests").document(requestId)
                            .update("status", "approved", "approvedAt", System.currentTimeMillis(), "customerNo", cleanNo);
                    toast("Customer approved");
                    dialog.dismiss();
                    loadNewCustomerRequests();
                    if (routeCustomerSelectedRoute.equals(cleanRoute)) loadRouteCustomersForManager(cleanRoute);
                })
                .addOnFailureListener(e -> toast("Approve failed: " + e.getMessage()));
    }

    private void showRouteCustomerManagerDialog() {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(14), dp(14), dp(14));
        box.setBackground(panelBg(dp(18), Color.argb(248, 7, 22, 45), Color.argb(252, 2, 8, 20), Color.rgb(255, 122, 24)));
        d.setContentView(box);

        TextView title = tv("Route Customer List", 20, true, Color.rgb(255, 180, 70));
        title.setGravity(Gravity.CENTER);
        box.addView(title, lp(-1, -2, 0, 0, 0, dp(10)));

        routeCustomerSearchInput = field(box, "Route Number", "");
        routeCustomerSearchInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        Button load = actionButton("Display Customers", Color.rgb(255, 122, 24));
        load.setOnClickListener(v -> {
            routeCustomerPage = 0;
            routeCustomerSelectedRoute = normalizeRouteNo(routeCustomerSearchInput.getText().toString());
            loadRouteCustomersForManager(routeCustomerSelectedRoute);
        });
        box.addView(load, lp(-1, dp(52), 0, 0, 0, dp(8)));

        ScrollView customerScroll = new ScrollView(this);
        customerScroll.setFillViewport(false);
        routeCustomerList = new LinearLayout(this);
        routeCustomerList.setOrientation(LinearLayout.VERTICAL);
        customerScroll.addView(routeCustomerList, new ScrollView.LayoutParams(-1, -2));
        box.addView(customerScroll, lp(-1, dp(430), 0, 0, 0, dp(8)));

        Button close = actionButton("Close", C_RED);
        close.setOnClickListener(v -> d.dismiss());
        box.addView(close, lp(-1, dp(50), 0, dp(8), 0, 0));

        d.show();
        Window win = d.getWindow();
        if (win != null) { win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .96), -2); }
    }


    private int customerSortValue(String customerNo) {
        try {
            String digits = normalizeCustomerNo(customerNo).replaceAll("[^0-9]", "");
            if (digits.isEmpty()) return Integer.MAX_VALUE;
            return Integer.parseInt(digits);
        } catch (Exception e) {
            return Integer.MAX_VALUE;
        }
    }

    private void loadRouteCustomersForManager(String routeNo) {
        if (routeCustomerList == null) return;
        routeCustomerList.removeAllViews();
        if (routeNo == null || routeNo.trim().isEmpty()) {
            routeCustomerList.addView(tv("Route number දාන්න", 12, true, C_RED));
            return;
        }
        FirebaseFirestore.getInstance().collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID)
                .collection("routeCustomers").document(routeNo).collection("customers")
                .get()
                .addOnSuccessListener(q -> {
                    ArrayList<DocumentSnapshot> docs = new ArrayList<>();
                    for (DocumentSnapshot d : q.getDocuments()) {
                        Object activeObj = d.get("isActive");
                        Object activeObj2 = d.get("active");
                        Object deletedObj = d.get("deleted");
                        boolean deleted = Boolean.TRUE.equals(deletedObj);
                        boolean inactive = Boolean.FALSE.equals(activeObj) || Boolean.FALSE.equals(activeObj2);
                        if (!deleted && !inactive) docs.add(d);
                    }
                    Collections.sort(docs, (a,b) -> Integer.compare(customerSortValue(docString(a,"customerNo","0")), customerSortValue(docString(b,"customerNo","0"))));
                    renderRouteCustomerPage(routeNo, docs);
                })
                .addOnFailureListener(e -> routeCustomerList.addView(tv("Load failed: " + e.getMessage(), 12, true, C_RED)));
    }

    private void renderRouteCustomerPage(String routeNo, ArrayList<DocumentSnapshot> docs) {
        if (routeCustomerList == null) return;
        routeCustomerList.removeAllViews();
        int pageSize = 20;
        int totalPages = Math.max(1, (docs.size() + pageSize - 1) / pageSize);
        if (routeCustomerPage >= totalPages) routeCustomerPage = totalPages - 1;
        int start = routeCustomerPage * pageSize;
        int end = Math.min(start + pageSize, docs.size());
        routeCustomerList.addView(tv("Route " + routeNo + " | " + docs.size() + " customers | Page " + (routeCustomerPage+1) + "/" + totalPages, 13, true, C_CYAN));
        for (int i=start; i<end; i++) addRouteCustomerRow(routeNo, docs.get(i));
        Space bottomSpace = new Space(this);
        routeCustomerList.addView(bottomSpace, new LinearLayout.LayoutParams(1, dp(10)));
        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        Button prev = actionButton("Prev", C_PURPLE);
        prev.setOnClickListener(v -> { if (routeCustomerPage > 0) { routeCustomerPage--; renderRouteCustomerPage(routeNo, docs); } });
        Button next = actionButton("Next", C_GOLD);
        next.setOnClickListener(v -> { if (routeCustomerPage < totalPages - 1) { routeCustomerPage++; renderRouteCustomerPage(routeNo, docs); } });
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(92), dp(42));
        pLp.setMargins(0, 0, dp(10), 0);
        nav.addView(prev, pLp);
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(dp(92), dp(42));
        nav.addView(next, nLp);
        routeCustomerList.addView(nav, lp(-1, -2, 0, dp(8), 0, dp(6)));
    }

    private void addRouteCustomerRow(String routeNo, DocumentSnapshot d) {
        String id = d.getId();
        String no = docString(d, "customerNo", "");
        String name = docString(d, "name", docString(d, "customerName", ""));
        String phone = docString(d, "phone", "-");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        row.setBackground(outlineBg(dp(12), Color.argb(15, 0, 217, 255), Color.argb(45, 0, 217, 255)));
        row.addView(tv(no + " - " + name, 13, true, C_TEXT));
        row.addView(tv("Phone: " + phone, 11, true, C_MUTED));
        LinearLayout btns = new LinearLayout(this);
        Button edit = actionButton("Edit", C_CYAN);
        edit.setOnClickListener(v -> showEditRouteCustomerDialog(routeNo, id, d));
        Button del = actionButton("Delete", C_RED);
        del.setOnClickListener(v -> deleteRouteCustomer(routeNo, id));
        btns.addView(edit, new LinearLayout.LayoutParams(0, dp(42), 1));
        btns.addView(del, new LinearLayout.LayoutParams(0, dp(42), 1));
        row.addView(btns, lp(-1, -2, 0, dp(6), 0, 0));
        routeCustomerList.addView(row, lp(-1, -2, 0, dp(4), 0, dp(4)));
    }

    private void showEditRouteCustomerDialog(String routeNo, String docId, DocumentSnapshot d) {
        final Dialog dialog = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(14), dp(14), dp(14));
        box.setBackground(panelBg(dp(18), Color.argb(248, 7, 22, 45), Color.argb(252, 2, 8, 20), C_CYAN));
        dialog.setContentView(box);
        EditText no = field(box, "Customer Number", docString(d, "customerNo", ""));
        EditText name = field(box, "Name", docString(d, "name", docString(d, "customerName", "")));
        EditText phone = field(box, "Phone", docString(d, "phone", "-"));
        EditText address = field(box, "Address", docString(d, "address", ""));
        Button save = actionButton("Save", C_GREEN);
        save.setOnClickListener(v -> {
            String newNo = normalizeCustomerNo(no.getText().toString());
            String routeName = docString(d, "routeName", "");
            String newDoc = customerDocId(routeNo, newNo);
            HashMap<String,Object> data = new HashMap<>();
            data.put("customerNo", newNo);
            data.put("customerNumber", newNo);
            data.put("name", name.getText().toString());
            data.put("customerName", name.getText().toString());
            data.put("phone", phone.getText().toString());
            data.put("address", address.getText().toString());
            data.put("routeNumber", routeNo);
            data.put("routeName", routeName);
            data.put("route", routeNo + " - " + routeName);
            data.put("isActive", true);
            data.put("factoryId", FIRESTORE_FACTORY_ID);
            data.put("updatedAt", System.currentTimeMillis());
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID).collection("routeCustomers").document(routeNo).collection("customers").document(newDoc).set(data)
                    .addOnSuccessListener(x -> {
                        if (!newDoc.equals(docId)) db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID).collection("routeCustomers").document(routeNo).collection("customers").document(docId).delete();
                        db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID).collection("customers").document(newDoc).set(data);
                        toast("Customer saved");
                        dialog.dismiss();
                        loadRouteCustomersForManager(routeNo);
                    });
        });
        box.addView(save, lp(-1, dp(52)));
        dialog.show();
        Window win = dialog.getWindow();
        if (win != null) { win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .92), -2); }
    }

    private void deleteRouteCustomer(String routeNo, String docId) {
        new AlertDialog.Builder(this)
                .setTitle("Delete customer?")
                .setMessage(docId)
                .setPositiveButton("Delete", (d,w) -> {
                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    HashMap<String, Object> data = new HashMap<>();
                    data.put("isActive", false);
                    data.put("active", false);
                    data.put("deleted", true);
                    data.put("deletedAt", System.currentTimeMillis());
                    data.put("updatedAt", System.currentTimeMillis());
                    db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID).collection("routeCustomers").document(routeNo).collection("customers").document(docId).update(data);
                    db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID).collection("customers").document(docId).update(data)
                            .addOnSuccessListener(x -> { toast("Customer inactive කළා. Route App QR sync කළාම list එකෙන් ඉවත් වේ."); loadRouteCustomersForManager(routeNo); })
                            .addOnFailureListener(e -> { toast("Inactive update failed: " + e.getMessage()); loadRouteCustomersForManager(routeNo); });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }


    private void showFactoryResetDialog() {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(panelBg(dp(18), Color.argb(248, 55, 8, 12), Color.argb(252, 18, 3, 8), C_RED));
        d.setContentView(box);

        TextView title = tv("Special Factory Reset", 21, true, Color.WHITE);
        title.setGravity(Gravity.CENTER);
        box.addView(title, lp(-1, -2, 0, 0, 0, dp(10)));

        TextView warn = tv("මෙය Firebase route/customer/live/request data මකයි. allowedUsers/admin Gmail තබාගනී. Password එක මෙතැන පෙන්වන්නේ නැහැ.", 13, true, Color.rgb(255, 210, 210));
        warn.setGravity(Gravity.CENTER);
        box.addView(warn, lp(-1, -2, 0, 0, 0, dp(10)));

        EditText pass = field(box, "Password", "");
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);

        CheckBox deleteBackup = new CheckBox(this);
        deleteBackup.setText("Selected backup folder files ද මකන්න");
        deleteBackup.setTextColor(Color.WHITE);
        deleteBackup.setTextSize(13);
        box.addView(deleteBackup, lp(-1, -2, 0, dp(4), 0, dp(10)));

        Button clear = actionButton("CONFIRM CLEAR", C_RED);
        clear.setOnClickListener(v -> {
            String p = pass.getText() == null ? "" : pass.getText().toString().trim();
            if (!"NLK2122".equals(p)) {
                toast("Wrong password");
                return;
            }
            d.dismiss();
            showFactoryResetConfirmDialog(deleteBackup.isChecked());
        });
        box.addView(clear, lp(-1, dp(54), 0, 0, 0, dp(8)));

        Button cancel = actionButton("Cancel", C_CYAN);
        cancel.setOnClickListener(v -> d.dismiss());
        box.addView(cancel, lp(-1, dp(50)));

        d.show();
        Window win = d.getWindow();
        if (win != null) { win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .92), -2); }
    }


    private void showFactoryResetConfirmDialog(boolean clearBackupFolder) {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setBackground(panelBg(dp(22), Color.argb(250, 60, 7, 12), Color.argb(252, 18, 3, 8), C_RED));
        d.setContentView(box);

        TextView title = tv("ස්ථිරවම මකනවද?", 22, true, Color.WHITE);
        title.setGravity(Gravity.CENTER);
        box.addView(title, lp(-1, -2, 0, 0, 0, dp(10)));

        TextView msg = tv("ඔබ OK කළොත් Firebase/Backup වල reset කිරීමට තෝරාගත් data මකයි. මෙම ක්‍රියාව ආපසු ගන්න බැහැ.\n\nස්ථිරවම මකන්නද?", 14, true, Color.rgb(255, 225, 225));
        msg.setGravity(Gravity.CENTER);
        msg.setLineSpacing(0, 1.15f);
        msg.setPadding(dp(10), dp(10), dp(10), dp(10));
        msg.setBackground(outlineBg(dp(15), Color.argb(18, 255, 255, 255), Color.argb(60, 255, 255, 255)));
        box.addView(msg, lp(-1, -2, 0, 0, 0, dp(14)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        box.addView(row, lp(-1, -2));

        Button cancel = actionButton("CANCEL", C_CYAN);
        cancel.setOnClickListener(v -> d.dismiss());
        row.addView(cancel, new LinearLayout.LayoutParams(0, dp(52), 1));

        Space sp = new Space(this);
        row.addView(sp, new LinearLayout.LayoutParams(dp(10), 1));

        Button ok = actionButton("OK", C_RED);
        ok.setOnClickListener(v -> {
            d.dismiss();
            performFactoryReset(clearBackupFolder);
        });
        row.addView(ok, new LinearLayout.LayoutParams(0, dp(52), 1));

        d.show();
        Window win = d.getWindow();
        if (win != null) { win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); win.setLayout((int)(getResources().getDisplayMetrics().widthPixels * .92), -2); }
    }

    private void performFactoryReset(boolean clearBackupFolder) {
        toast("Factory reset started...");
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // Keep allowedUsers so owner/admin can still login after reset.
        deleteCollection(db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID).collection("routes"));
        deleteCollection(db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID).collection("customers"));
        deleteCollection(db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID).collection("newCustomerRequests"));
        deleteCollection(db.collection("dailyEmailQueue"));

        for (int r = 1; r <= MAX_ROUTE_NUMBER_TO_READ; r++) {
            String routeNo = String.valueOf(r);
            deleteCollection(db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID)
                    .collection("routeCustomers").document(routeNo).collection("customers"));
            deleteRouteDaysWithRecords(db, routeNo);
            deleteCollection(db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID)
                    .collection("pcJson").document(routeNo).collection("days"));
        }

        registeredQR.clear();
        liveRoutes.clear();
        compareRoutes.clear();
        customerChartPoints.clear();
        todayRecordItems.clear();
        saveRegisteredQR();

        if (clearBackupFolder) clearSelectedBackupFolderFiles();

        newCustomerPendingCount = 0;
        renderNav();
        showHome();
        toast("Firebase reset command sent. Large data may take a little time.");
    }


    private void deleteRouteDaysWithRecords(FirebaseFirestore db, String routeNo) {
        db.collection(FIRESTORE_FACTORIES).document(FIRESTORE_FACTORY_ID)
                .collection(FIRESTORE_ROUTE_COLLECTION).document(routeNo).collection("days")
                .get()
                .addOnSuccessListener(days -> {
                    for (DocumentSnapshot day : days.getDocuments()) {
                        day.getReference().collection("records").get().addOnSuccessListener(records -> {
                            for (DocumentSnapshot rec : records.getDocuments()) rec.getReference().delete();
                            day.getReference().delete();
                        });
                    }
                });
    }

    private void deleteCollection(com.google.firebase.firestore.CollectionReference ref) {
        ref.get().addOnSuccessListener(q -> {
            for (DocumentSnapshot d : q.getDocuments()) {
                d.getReference().delete();
            }
        }).addOnFailureListener(e -> toast("Delete failed: " + e.getMessage()));
    }

    private void clearSelectedBackupFolderFiles() {
        if (backupFolderUri == null) {
            toast("Backup folder not selected");
            return;
        }
        try {
            Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(backupFolderUri, DocumentsContract.getTreeDocumentId(backupFolderUri));
            try (Cursor c = getContentResolver().query(childrenUri, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                if (c != null) {
                    while (c.moveToNext()) {
                        String id = c.getString(0);
                        Uri docUri = DocumentsContract.buildDocumentUriUsingTree(backupFolderUri, id);
                        try { DocumentsContract.deleteDocument(getContentResolver(), docUri); } catch (Exception ignored) {}
                    }
                }
            }
            toast("Selected backup folder cleared");
        } catch (Exception e) {
            toast("Backup folder clear failed: " + e.getMessage());
        }
    }
    private boolean hasBluetoothPermission() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            return ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED;

        } else {

            return ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED;
        }
    }
    private void autoBackupRegisteredText() {
        if (backupFolderUri == null || registeredQR.isEmpty()) return;
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("LAKSAKANDA TEA FACTORY - ROUTE QR REGISTER\n");
            sb.append("Updated: ").append(new SimpleDateFormat("yyyy-MM-dd h.mm a", Locale.US).format(new Date()).toLowerCase(Locale.US).replace("am","a.m").replace("pm","p.m")).append("\n\n");
            for (RouteQR r : registeredQR) {
                sb.append(r.routeNo).append(", ").append(r.routeName).append(", ").append(r.collector).append("\n");
            }
            writeTextToBackupFolder("laksakanda_route_qr_register.txt", sb.toString());
        } catch (Exception ignored) {}
    }

    private void writeTextToBackupFolder(String fileName, String text) throws Exception {
        Uri parentUri = DocumentsContract.buildDocumentUriUsingTree(backupFolderUri, DocumentsContract.getTreeDocumentId(backupFolderUri));
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(backupFolderUri, DocumentsContract.getTreeDocumentId(backupFolderUri));
        Uri existing = null;
        try (Cursor c = getContentResolver().query(childrenUri, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (c != null) {
                while (c.moveToNext()) {
                    String id = c.getString(0);
                    String name = c.getString(1);
                    if (fileName.equals(name)) {
                        existing = DocumentsContract.buildDocumentUriUsingTree(backupFolderUri, id);
                        break;
                    }
                }
            }
        }
        Uri fileUri = existing != null ? existing : DocumentsContract.createDocument(getContentResolver(), parentUri, "text/plain", fileName);
        if (fileUri == null) return;
        try (OutputStream os = getContentResolver().openOutputStream(fileUri, "wt")) {
            os.write(text.getBytes("UTF-8"));
        }
    }

    private void loadRegisteredQR() {
        registeredQR.clear();
        try { JSONArray arr = new JSONArray(getPreferences(MODE_PRIVATE).getString("registeredQR", "[]")); for (int i=0;i<arr.length();i++) registeredQR.add(RouteQR.fromJson(arr.getJSONObject(i))); } catch(Exception ignored) {}
        String saved = getPreferences(MODE_PRIVATE).getString("backupFolderUri", null); if (saved != null) backupFolderUri = Uri.parse(saved);
    }
    private void saveRegisteredQR() { try { JSONArray arr = new JSONArray(); for(RouteQR r: registeredQR) arr.put(r.toJson()); getPreferences(MODE_PRIVATE).edit().putString("registeredQR", arr.toString()).apply(); } catch(Exception ignored) {} }
    private String readAll(InputStream is) throws IOException { ByteArrayOutputStream bos = new ByteArrayOutputStream(); byte[] buf = new byte[4096]; int n; while((n=is.read(buf))!=-1) bos.write(buf,0,n); return bos.toString("UTF-8"); }


    private boolean isFirebaseConfigured() {
        return true;
    }


    private void startFirebaseRouteSync() {
        startFirestoreTodayLiveSync();
    }

    private void startFirestoreTodayLiveSync() {
        try {
            FirebaseApp.initializeApp(this);
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            String today = getPhoneDate();
            activeRouteDataDate = today;

            clearFirestoreListeners();
            firestoreRouteMap.clear();
            latestRecordCache.clear();
            firestoreCustomerPointMap.clear();
            firestoreRouteScoreMap.clear();
            firestoreRecordBackupMap.clear();
            todayRecordItems.clear();
            liveUpdateLines.clear();
            liveUpdateScoreMap.clear();
            routeNameCache.clear();
            collectorNameCache.clear();
            firebaseReadConnected = false;
            applyFirebaseRoutes(new ArrayList<>());

            // Performance Optimization:
            // Instead of listening to 999 routes blindly, listen to a "routeStatus" collection 
            // to find which routes are actually active today, OR listen to routes that are 
            // in the registeredQR list first, then others.
            // For now, let's optimize by listening only to registered routes + a smaller range if needed.
            
            HashSet<String> routesToListen = new HashSet<>();
            for (RouteQR r : registeredQR) routesToListen.add(normalizeRouteNo(r.routeNo));
            
            // Also listen to any route that has records today using a collectionGroup query (more efficient)
            // But user specifically confirmed the direct path. Let's stick to direct path but 
            // only for routes we know exist or registered.
            
            // Routes 1-20 listen කරනවා (actual routes 16ක් + buffer 4)
            // listenToRegisteredRoutesSync() auto new routes detect කරනවා
            for (int i = 1; i <= 20; i++) routesToListen.add(String.valueOf(i));

            for (String routeKey : routesToListen) {
                listenToRoute(db, today, routeKey);
            }
            
            // Cross-device Sync: Listen to the registeredRoutes collection in Firestore
            listenToRegisteredRoutesSync(db);
            
        } catch (Exception ignored) {}
    }

    private void listenToRoute(FirebaseFirestore db, String today, String routeKey) {
        ListenerRegistration listener = db.collection(FIRESTORE_FACTORIES)
                .document(FIRESTORE_FACTORY_ID)
                .collection(FIRESTORE_ROUTE_COLLECTION)
                .document(routeKey)
                .collection("days")
                .document(today)
                .collection("records")
                .addSnapshotListener((records, error) -> {
                    if (error != null) {
                        firebaseReadConnected = false;
                        updateLiveStateText();
                        firestoreRouteMap.remove(routeKey);
                        refreshRoutesFromMap();
                        return;
                    }

                    if (records == null || records.isEmpty()) {
                        firebaseReadConnected = true;
                        updateLiveStateText();
                        firestoreRouteMap.remove(routeKey);
                        refreshRoutesFromMap();
                        return;
                    }

                    firebaseReadConnected = true;
                    updateLiveStateText();

                    int totalNet = 0;
                    int recordCount = 0;
                    String routeName = routeNameCache.containsKey(routeKey)
                            ? routeNameCache.get(routeKey)
                            : "Route " + routeKey;
                    String collector = collectorNameCache.containsKey(routeKey) ? collectorNameCache.get(routeKey) : "-";
                    DocumentSnapshot latest = null;
                    long bestScore = Long.MIN_VALUE;
                    ArrayList<CustomerChartPoint> points = new ArrayList<>();
                    ArrayList<RecordBackupItem> backupItems = new ArrayList<>();

                    for (DocumentSnapshot rec : records.getDocuments()) {
                        recordCount++;
                        routeName = docString(rec, "routeName", routeName);
                        collector = docString(rec, "collectorName", docString(rec, "collector", collector));
                        routeNameCache.put(routeKey, routeName);
                        collectorNameCache.put(routeKey, collector);

                        int netKg = docInt(rec, "netKg", docInt(rec, "lastWeightKg", docInt(rec, "grossKg", 0)));
                        totalNet += netKg;

                        long score = docLong(rec, "createdAt", Long.MIN_VALUE);
                        if (score == Long.MIN_VALUE) score = docLong(rec, "lastSyncAt", Long.MIN_VALUE);
                        if (score == Long.MIN_VALUE) score = parseTimeScore(docString(rec, "time", ""));
                        if (score == Long.MIN_VALUE) score = rec.getId().hashCode();

                        String customerNo = docString(rec, "customerNo", docString(rec, "customerNumber", ""));
                        if (customerNo.trim().isEmpty()) customerNo = String.valueOf(recordCount);
                        points.add(new CustomerChartPoint(routeKey, netKg, score));
                        backupItems.add(RecordBackupItem.fromDoc(routeKey, routeName, collector, rec, netKg, score));

                        if (latest == null || score >= bestScore) {
                            bestScore = score;
                            latest = rec;
                        }
                    }

                    Collections.sort(points, (a, b) -> Long.compare(a.sortScore, b.sortScore));
                    Collections.sort(backupItems, (a, b) -> Long.compare(a.sortScore, b.sortScore));

                    String customerNo = "";
                    String customerName = "";
                    int lastWeight = 0;
                    String time = "";
                    if (latest != null) {
                        customerNo = docString(latest, "customerNo", docString(latest, "customerNumber", docString(latest, "lastCustomerNumber", "")));
                        customerName = docString(latest, "customerName", docString(latest, "lastCustomerName", ""));
                        lastWeight = docInt(latest, "netKg", docInt(latest, "lastWeightKg", docInt(latest, "grossKg", 0)));
                        time = docString(latest, "time", "");
                    }

                    String lastCustomer = buildCustomerLabel(customerNo, customerName, collector, recordCount);
                    String lastUpdated = today + (time.trim().isEmpty() ? "" : " • " + formatDisplayTime(time));
                    RouteLive route = new RouteLive(routeKey, routeName, lastWeight, totalNet, lastCustomer, lastUpdated);

                    latestRecordCache.put(routeKey, new LatestRecord(customerNo, customerName, lastWeight, time));
                    firestoreRouteScoreMap.put(routeKey, bestScore);
                    firestoreCustomerPointMap.put(routeKey, points);
                    firestoreRecordBackupMap.put(routeKey, backupItems);
                    firestoreRouteMap.put(routeKey, route);
                    addLiveUpdateLine(routeKey, customerNo, customerName, bestScore);

                    refreshRoutesFromMap();
                    scheduleTodayRouteDataBackupDebounced();
                });
        firestoreDirectListeners.add(listener);
    }

    private void listenToRegisteredRoutesSync(FirebaseFirestore db) {
        if (registeredRoutesSyncListener != null) {
            registeredRoutesSyncListener.remove();
            registeredRoutesSyncListener = null;
        }
        registeredRoutesSyncListener = db.collection(FIRESTORE_FACTORIES)
                .document(FIRESTORE_FACTORY_ID)
                .collection("registeredRoutes")
                .addSnapshotListener((snapshots, e) -> {
                    if (snapshots != null) {
                        boolean changed = false;
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            RouteQR remote = RouteQR.fromFirestore(doc);
                            if (remote != null) {
                                boolean exists = false;
                                for (int i = 0; i < registeredQR.size(); i++) {
                                    if (registeredQR.get(i).routeNo.equalsIgnoreCase(remote.routeNo)) {
                                        if (!registeredQR.get(i).payload.equals(remote.payload)) {
                                            registeredQR.set(i, remote);
                                            changed = true;
                                        }
                                        exists = true;
                                        break;
                                    }
                                }
                                if (!exists) {
                                    registeredQR.add(0, remote);
                                    changed = true;
                                    // Start listening to this new route's live data
                                    listenToRoute(db, getPhoneDate(), normalizeRouteNo(remote.routeNo));
                                }
                            }
                        }
                        if (changed) {
                            saveRegisteredQR();
                            runOnUiThread(() -> {
                                if ("qr".equals(currentPage)) renderRegisteredList();
                                renderNav();
                            });
                        }
                    }
                });
    }

    private String getRouteIdFromRecordPath(DocumentSnapshot rec) {
        try {
            // records/{autoId} -> parent records -> parent day doc -> parent days -> parent route doc
            if (rec.getReference().getParent() != null
                    && rec.getReference().getParent().getParent() != null
                    && rec.getReference().getParent().getParent().getParent() != null
                    && rec.getReference().getParent().getParent().getParent().getParent() != null) {
                return rec.getReference().getParent().getParent().getParent().getParent().getId();
            }
        } catch (Exception ignored) {}
        return "0";
    }

    private String getDateFromRecordPath(DocumentSnapshot rec) {
        try {
            // records/{autoId} -> parent records -> parent day doc
            if (rec.getReference().getParent() != null
                    && rec.getReference().getParent().getParent() != null) {
                return rec.getReference().getParent().getParent().getId();
            }
        } catch (Exception ignored) {}
        return "";
    }

    private String getFactoryIdFromRecordPath(DocumentSnapshot rec) {
        try {
            // records/{autoId} -> day doc -> days -> route doc -> routeCollections -> factory doc
            if (rec.getReference().getParent() != null
                    && rec.getReference().getParent().getParent() != null
                    && rec.getReference().getParent().getParent().getParent() != null
                    && rec.getReference().getParent().getParent().getParent().getParent() != null
                    && rec.getReference().getParent().getParent().getParent().getParent().getParent() != null
                    && rec.getReference().getParent().getParent().getParent().getParent().getParent().getParent() != null) {
                return rec.getReference().getParent().getParent().getParent().getParent().getParent().getParent().getId();
            }
        } catch (Exception ignored) {}
        return "";
    }

    private void clearFirestoreListeners() {
        if (firestoreDaysListener != null) {
            firestoreDaysListener.remove();
            firestoreDaysListener = null;
        }
        for (ListenerRegistration listener : firestoreDirectListeners) {
            if (listener != null) listener.remove();
        }
        firestoreDirectListeners.clear();
        for (ListenerRegistration listener : firestoreRecordListeners.values()) {
            if (listener != null) listener.remove();
        }
        firestoreRecordListeners.clear();
        if (newCustomerRequestsListener != null) {
            newCustomerRequestsListener.remove();
            newCustomerRequestsListener = null;
        }
        if (registeredRoutesSyncListener != null) {
            registeredRoutesSyncListener.remove();
            registeredRoutesSyncListener = null;
        }
        latestRecordCache.clear();
        firestoreCustomerPointMap.clear();
        customerChartPoints.clear();
    }

    private RouteLive routeFromDayDoc(DocumentSnapshot doc, String routeKey, String today) {
        String routeRaw = docString(doc, "routeNumber", routeKey);
        String routeNo = formatRouteNo(routeRaw); // shows 1, 2, 10, not R-01
        String routeName = docString(doc, "routeName", "Route " + routeNo);
        String collector = docString(doc, "collectorName", docString(doc, "collector", "-"));

        int recordCount = docInt(doc, "recordCount", 0);
        int totalWeight = docInt(doc, "totalNetKg", docInt(doc, "totalGrossKg", 0));

        int lastWeight = docInt(doc, "lastWeightKg",
                docInt(doc, "lastNetKg",
                        docInt(doc, "netKg", 0)));

        String customerNo = docString(doc, "lastCustomerNumber",
                docString(doc, "lastCustomerNo",
                        docString(doc, "customerNo", "")));
        String customerName = docString(doc, "lastCustomerName",
                docString(doc, "lastCustomer",
                        docString(doc, "customerName", "")));

        String lastCustomer = buildCustomerLabel(customerNo, customerName, collector, recordCount);
        String lastUpdated = today + " • " + formatSyncTime(doc.get("lastSyncAt"));

        RouteLive route = new RouteLive(routeNo, routeName, lastWeight, totalWeight, lastCustomer, lastUpdated);
        LatestRecord cached = latestRecordCache.get(routeKey);
        if (cached != null) applyLatestRecordToRoute(route, cached, today);
        return route;
    }

    private void refreshRoutesFromMap() {
        ArrayList<RouteLive> updated = new ArrayList<>(firestoreRouteMap.values());
        Collections.sort(updated, (a, b) -> {
            int byWeight = Integer.compare(b.total, a.total);
            if (byWeight != 0) return byWeight;
            return safeRouteInt(a.route) - safeRouteInt(b.route);
        });

        ArrayList<RecordBackupItem> backupRecords = new ArrayList<>();
        ArrayList<String> backupKeys = new ArrayList<>(firestoreRecordBackupMap.keySet());
        Collections.sort(backupKeys, (a, b) -> safeRouteInt(a) - safeRouteInt(b));
        for (String key : backupKeys) {
            ArrayList<RecordBackupItem> list = firestoreRecordBackupMap.get(key);
            if (list != null) backupRecords.addAll(list);
        }
        todayRecordItems.clear();
        todayRecordItems.addAll(backupRecords);

        ArrayList<CustomerChartPoint> routePoints = new ArrayList<>();
        ArrayList<RouteLive> byRouteNo = new ArrayList<>(firestoreRouteMap.values());
        Collections.sort(byRouteNo, (a, b) -> safeRouteInt(a.route) - safeRouteInt(b.route));
        for (RouteLive r : byRouteNo) {
            long score = firestoreRouteScoreMap.containsKey(r.route) ? firestoreRouteScoreMap.get(r.route) : safeRouteInt(r.route);
            routePoints.add(new CustomerChartPoint(r.route, r.total, score));
        }

        firebaseReadConnected = firebaseReadConnected || !updated.isEmpty();
        updateLiveStateText();
        applyFirebaseRoutes(updated, routePoints);
    }

    private int safeRouteInt(String value) {
        try { return Integer.parseInt(String.valueOf(value).replaceAll("[^0-9]", "")); }
        catch (Exception e) { return 0; }
    }

    private String buildCustomerLabel(String customerNo, String customerName, String collector, int recordCount) {
        if (!customerNo.isEmpty() && !customerName.isEmpty()) return customerNo + " - " + customerName;
        if (!customerNo.isEmpty()) return customerNo;
        if (!customerName.isEmpty()) return customerName;
        if (!collector.equals("-")) return collector + " • Records: " + recordCount;
        return "Records: " + recordCount;
    }

    private void attachLatestRecordListener(DocumentSnapshot dayDoc, String routeKey, String today) {
        ListenerRegistration previous = firestoreRecordListeners.remove(routeKey);
        if (previous != null) previous.remove();

        // Listen to the whole records subcollection and select the newest record manually.
        // This avoids problems when orderBy("createdAt") fails or when the summary document
        // updates after the record listener and overwrites last weight/customer with 0.
        ListenerRegistration recordListener = dayDoc.getReference()
                .collection("records")
                .addSnapshotListener((records, error) -> {
                    if (error != null || records == null || records.isEmpty()) {
                        return;
                    }

                    DocumentSnapshot latest = null;
                    long bestTime = Long.MIN_VALUE;

                    for (DocumentSnapshot rec : records.getDocuments()) {
                        long t = docLong(rec, "createdAt", Long.MIN_VALUE);
                        if (t == Long.MIN_VALUE) t = docLong(rec, "lastSyncAt", Long.MIN_VALUE);
                        if (t == Long.MIN_VALUE) t = parseTimeScore(docString(rec, "time", ""));
                        if (t == Long.MIN_VALUE) t = rec.getId().hashCode();

                        if (latest == null || t >= bestTime) {
                            latest = rec;
                            bestTime = t;
                        }
                    }

                    if (latest == null) return;

                    String customerNo = docString(latest, "customerNo",
                            docString(latest, "customerNumber",
                                    docString(latest, "lastCustomerNumber", "")));
                    String customerName = docString(latest, "customerName",
                            docString(latest, "lastCustomerName", ""));
                    int netKg = docInt(latest, "netKg",
                            docInt(latest, "lastWeightKg",
                                    docInt(latest, "grossKg", 0)));
                    String time = docString(latest, "time", "");

                    LatestRecord latestRecord = new LatestRecord(customerNo, customerName, netKg, time);
                    latestRecordCache.put(routeKey, latestRecord);

                    RouteLive target = firestoreRouteMap.get(routeKey);
                    if (target == null) return;

                    applyLatestRecordToRoute(target, latestRecord, today);
                    firestoreRouteMap.put(routeKey, target);
                    refreshRoutesFromMap();
                });

        firestoreRecordListeners.put(routeKey, recordListener);
    }

    private void applyLatestRecordToRoute(RouteLive route, LatestRecord record, String today) {
        if (route == null || record == null) return;
        route.customer = buildCustomerLabel(record.customerNo, record.customerName, "-", 0);
        route.last = record.weightKg;
        if (record.time != null && !record.time.trim().isEmpty()) {
            route.time = today + " • " + formatDisplayTime(record.time);
        }
    }

    private long parseTimeScore(String time) {
        if (time == null) return Long.MIN_VALUE;
        try {
            String s = time.trim();
            if (s.isEmpty()) return Long.MIN_VALUE;
            String[] parts = s.split(":");
            if (parts.length < 2) return Long.MIN_VALUE;
            int hh = Integer.parseInt(parts[0].replaceAll("[^0-9]", ""));
            int mm = Integer.parseInt(parts[1].replaceAll("[^0-9]", ""));
            int ss = parts.length > 2 ? Integer.parseInt(parts[2].replaceAll("[^0-9]", "")) : 0;
            return hh * 3600L + mm * 60L + ss;
        } catch (Exception e) {
            return Long.MIN_VALUE;
        }
    }

    private String getPhoneDate() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private String getRouteIdFromPath(DocumentSnapshot doc) {
        try {
            if (doc.getReference().getParent() != null && doc.getReference().getParent().getParent() != null) {
                return doc.getReference().getParent().getParent().getId();
            }
        } catch (Exception ignored) {}
        return "0";
    }

    private int routeSortValue(String route) {
        try { return Integer.parseInt(route.replaceAll("[^0-9]", "")); }
        catch (Exception e) { return 9999; }
    }

    private boolean isNewerDay(DocumentSnapshot newer, DocumentSnapshot old) {
        String nd = docString(newer, "date", newer.getId());
        String od = docString(old, "date", old.getId());
        int dateCompare = nd.compareTo(od);
        if (dateCompare != 0) return dateCompare > 0;

        long nt = docLong(newer, "lastSyncAt", 0);
        long ot = docLong(old, "lastSyncAt", 0);
        return nt > ot;
    }

    private String formatRouteNo(String raw) {
        if (raw == null) return "0";
        String s = raw.trim();
        try {
            int n = Integer.parseInt(s.replaceAll("[^0-9]", ""));
            return String.valueOf(n);
        } catch (Exception e) {
            return s.replace("R-", "").replace("r-", "");
        }
    }

    private String formatSyncTime(Object v) {
        if (v == null) return "-";
        try {
            if (v instanceof Number) {
                long ms = ((Number) v).longValue();
                return new SimpleDateFormat("h.mm a", Locale.US).format(new Date(ms)).toLowerCase(Locale.US).replace("am","a.m").replace("pm","p.m");
            }
        } catch (Exception ignored) {}
        return String.valueOf(v);
    }

    private String formatDisplayTime(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.isEmpty()) return "";
        try {
            if (s.matches("^\\d{1,2}:\\d{2}(:\\d{2})?.*")) {
                String clean = s.split(" ")[0];
                String[] p = clean.split(":");
                int h = Integer.parseInt(p[0]);
                int m = Integer.parseInt(p[1]);
                Calendar c = Calendar.getInstance(); c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0);
                return new SimpleDateFormat("h.mm a", Locale.US).format(c.getTime()).toLowerCase(Locale.US).replace("am","a.m").replace("pm","p.m");
            }
            if (s.matches("^\\d{1,2}\\.\\d{2}.*")) return s.toLowerCase(Locale.US).replace("am","a.m").replace("pm","p.m");
        } catch (Exception ignored) {}
        return s;
    }

    private String formatRouteDialogTime(String text) {
        if (text == null) return "-";
        int idx = text.indexOf("•");
        if (idx >= 0) return text.substring(0, idx+1).trim() + " " + formatDisplayTime(text.substring(idx+1).trim());
        return formatDisplayTime(text);
    }

    private String docString(DocumentSnapshot doc, String key, String def) {
        Object v = doc.get(key);
        if (v == null) return def;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? def : s;
    }

    private long docLong(DocumentSnapshot doc, String key, long def) {
        Object v = doc.get(key);
        if (v == null) return def;
        if (v instanceof Number) return Math.round(((Number)v).doubleValue());
        try { return Math.round(Double.parseDouble(String.valueOf(v).trim())); }
        catch (Exception e) { return def; }
    }

    private int docInt(DocumentSnapshot doc, String key, int def) {
        Object v = doc.get(key);
        if (v == null) return def;
        if (v instanceof Number) return (int)Math.round(((Number)v).doubleValue());
        try { return (int)Math.round(Double.parseDouble(String.valueOf(v).replace("kg", "").trim())); }
        catch (Exception e) { return def; }
    }


    private void applyFirebaseRoutes(ArrayList<RouteLive> updated) {
        applyFirebaseRoutes(updated, new ArrayList<>());
    }

    private void applyFirebaseRoutes(ArrayList<RouteLive> updated, ArrayList<CustomerChartPoint> customerPoints) {
        Collections.sort(updated, (a, b) -> {
            int byWeight = Integer.compare(b.total, a.total);
            if (byWeight != 0) return byWeight;
            return routeSortValue(a.route) - routeSortValue(b.route);
        });
        runOnUiThread(() -> {
            liveRoutes.clear();
            liveRoutes.addAll(updated);
            customerChartPoints.clear();
            customerChartPoints.addAll(customerPoints);

            int[] colors = {C_CYAN, Color.rgb(16,141,255), C_GREEN, C_PURPLE, Color.rgb(255,70,209), Color.rgb(255,122,24), C_GOLD, Color.rgb(0,224,184), Color.rgb(66,103,255), Color.rgb(0,162,255), Color.rgb(34,224,122), Color.rgb(140,82,255)};
            compareRoutes.clear();
            for (int i = 0; i < liveRoutes.size(); i++) {
                RouteLive r = liveRoutes.get(i);
                compareRoutes.add(new RouteCompare(r.route, r.total, colors[i % colors.length]));
            }

            if (routeCountText != null) routeCountText.setText(String.valueOf(liveRoutes.size()));
            if (!liveRoutes.isEmpty()) {
                RouteLive latest = getLatestRouteByScore();
                if (todayTotalText != null) todayTotalText.setText(fmtNum(totalCompare()));
                if (lastWeightText != null) lastWeightText.setText(latest == null ? "0" : String.valueOf(latest.last));
                if (lastRouteText != null) lastRouteText.setText(latest == null ? "-" : latest.route);
            } else {
                if (todayTotalText != null) todayTotalText.setText("0");
                if (lastWeightText != null) lastWeightText.setText("0");
                if (lastRouteText != null) lastRouteText.setText("-");
            }

            if (currentPage.equals("home")) showHome();
            else if (currentPage.equals("chart")) showChart();
            else if (currentPage.equals("settings")) showSettings();
        });
    }

    private String snapString(DataSnapshot node, String key, String def) {
        Object v = node.child(key).getValue();
        if (v == null) return def;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? def : s;
    }

    private int snapInt(DataSnapshot node, String key, int def) {
        Object v = node.child(key).getValue();
        if (v == null) return def;
        if (v instanceof Number) return (int)Math.round(((Number)v).doubleValue());
        try { return (int)Math.round(Double.parseDouble(String.valueOf(v).replace("kg", "").trim())); }
        catch (Exception e) { return def; }
    }

    // No demo/test data is loaded. UI displays only real Firestore today data and latest records subcollection data.

    private int totalCompare(){ int s=0; for(RouteCompare r: compareRoutes) s+=r.total; return s; }
    private String fmtNum(int v){ return NumberFormat.getIntegerInstance(Locale.US).format(v); }
    private String formatKg(int v){ return fmtNum(v) + " kg"; }
    private String clean(String s, String def){ s = s == null ? "" : s.trim(); return s.isEmpty() ? def : s; }
    private void toast(String s){ Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private void hideKeyboard(){ try{ ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);}catch(Exception ignored){} }
    private TextView tv(String text, int sp, boolean bold, int color){ TextView t=new TextView(this); t.setText(text); t.setTextSize(sp); t.setTextColor(color); if(bold)t.setTypeface(Typeface.DEFAULT_BOLD); return t; }
    private LinearLayout.LayoutParams lp(int w,int h){ return new LinearLayout.LayoutParams(w,h); }
    private LinearLayout.LayoutParams lp(int w,int h,int l,int t,int r,int b){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h); p.setMargins(l,t,r,b); return p; }
    private int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density + .5f); }

    private void raise(View v, int elevationDp) {
        v.setElevation(dp(elevationDp));
        v.setTranslationZ(dp(1));
    }

    private Drawable panelBg(int radius, int c1, int c2, int stroke) {
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                ColorUtils.mix(c1, Color.WHITE, 0.07f), c1, c2, ColorUtils.mix(c2, Color.BLACK, 0.16f)
        });
        gd.setCornerRadius(radius);
        gd.setStroke(dp(1), Color.argb(160, Color.red(stroke), Color.green(stroke), Color.blue(stroke)));
        GradientDrawable gloss = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Color.argb(42,255,255,255), Color.TRANSPARENT});
        gloss.setCornerRadius(radius);
        GradientDrawable shade = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{Color.argb(72,0,0,0), Color.TRANSPARENT});
        shade.setCornerRadius(radius);
        return new LayerDrawable(new Drawable[]{gd, gloss, shade});
    }

    private Drawable outlineBg(int radius, int fill, int stroke){
        GradientDrawable gd=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{ColorUtils.mix(fill, Color.WHITE, 0.06f), fill, ColorUtils.mix(fill, Color.BLACK, 0.18f)});
        gd.setCornerRadius(radius);
        gd.setStroke(dp(1), Color.argb(150, Color.red(stroke), Color.green(stroke), Color.blue(stroke)));
        GradientDrawable gloss = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Color.argb(34,255,255,255), Color.TRANSPARENT});
        gloss.setCornerRadius(radius);
        return new LayerDrawable(new Drawable[]{gd, gloss});
    }
    private Drawable embossBg(int radius, int accent) { return panelBg(radius, Color.argb(248, 13,31,61), Color.argb(252,4,14,31), accent); }
    private Drawable routeBg(boolean active) { return panelBg(dp(18), Color.argb(240,6,21,44), Color.argb(250,3,10,24), active ? C_CYAN : Color.argb(150,0,217,255)); }


    @Override protected void onDestroy() {
        clearFirestoreListeners();
        printerHandler.removeCallbacksAndMessages(null);
        if (routeDataBackupRunnable != null) handler.removeCallbacks(routeDataBackupRunnable);
        if (midnightBackupRunnable != null) handler.removeCallbacks(midnightBackupRunnable);
        super.onDestroy();
    }

    static class ColorUtils {
        static int mix(int color, int with, float amount) {
            float inv = 1f - amount;
            return Color.argb(
                    Math.round(Color.alpha(color) * inv + Color.alpha(with) * amount),
                    Math.round(Color.red(color) * inv + Color.red(with) * amount),
                    Math.round(Color.green(color) * inv + Color.green(with) * amount),
                    Math.round(Color.blue(color) * inv + Color.blue(with) * amount)
            );
        }
    }

    static class LatestRecord { String customerNo, customerName, time; int weightKg; LatestRecord(String no,String name,int weight,String tm){customerNo=no;customerName=name;weightKg=weight;time=tm;} }
    static class RouteLive { String route, routeName, customer, time; int last,total; RouteLive(String r,String rn,int l,int t,String c,String ti){route=r;routeName=rn;last=l;total=t;customer=c;time=ti;} }
    static class RouteCompare { String route; int total,color; RouteCompare(String r,int t,int c){route=r;total=t;color=c;} }
    static class CustomerChartPoint { String customerNo; int kg; long sortScore; CustomerChartPoint(String c,int k,long s){customerNo=c;kg=k;sortScore=s;} }
    static class RecordBackupItem { String routeNo,routeName,collector,recordId,customerNo,customerName,time; int grossKg,netKg,waterKg,bagKg,deductionKg; long sortScore;
        RecordBackupItem(String rn,String rname,String col,String rid,String cno,String cname,String tm,int gross,int net,int water,int bag,int deduction,long score){routeNo=rn;routeName=rname;collector=col;recordId=rid;customerNo=cno;customerName=cname;time=tm;grossKg=gross;netKg=net;waterKg=water;bagKg=bag;deductionKg=deduction;sortScore=score;}
        static RecordBackupItem fromDoc(String routeNo,String routeName,String collector,DocumentSnapshot rec,int netKg,long score){ return new RecordBackupItem(routeNo, routeName, collector, rec.getId(), val(rec,"customerNo", val(rec,"customerNumber","")), val(rec,"customerName", ""), val(rec,"time", ""), num(rec,"grossKg",0), netKg, num(rec,"waterDeductionKg",0), num(rec,"bagDeductionKg",0), num(rec,"deductionKg",0), score); }
        static String val(DocumentSnapshot d,String k,String def){ Object v=d.get(k); return v==null?def:String.valueOf(v); }
        static int num(DocumentSnapshot d,String k,int def){ Object v=d.get(k); if(v instanceof Number)return (int)Math.round(((Number)v).doubleValue()); try{return (int)Math.round(Double.parseDouble(String.valueOf(v)));}catch(Exception e){return def;} }
        JSONObject toJson(String date) throws JSONException { JSONObject o=new JSONObject(); o.put("date",date); o.put("routeNo",routeNo); o.put("routeName",routeName); o.put("collector",collector); o.put("recordId",recordId); o.put("customerNo",customerNo); o.put("customerName",customerName); o.put("time",time); o.put("grossKg",grossKg); o.put("netKg",netKg); o.put("waterDeductionKg",waterKg); o.put("bagDeductionKg",bagKg); o.put("deductionKg",deductionKg); o.put("sortScore",sortScore); return o; }
    }
    static class RouteQR { 
        String routeNo,routeName,collector,payload; 
        RouteQR(String a,String b,String c,String d){routeNo=a;routeName=b;collector=c;payload=d;} 
        JSONObject toJson() throws JSONException { JSONObject o=new JSONObject(); o.put("routeNo",routeNo);o.put("routeName",routeName);o.put("collector",collector);o.put("payload",payload);return o;} 
        static RouteQR fromJson(JSONObject o) throws JSONException { return new RouteQR(o.optString("routeNo"),o.optString("routeName"),o.optString("collector"),o.optString("payload")); } 
        
        public Map<String, Object> toFirestoreMap() {
            HashMap<String, Object> m = new HashMap<>();
            m.put("routeNo", routeNo);
            m.put("routeName", routeName);
            m.put("collector", collector);
            m.put("payload", payload);
            m.put("updatedAt", System.currentTimeMillis());
            return m;
        }

        public static RouteQR fromFirestore(DocumentSnapshot d) {
            try {
                String no = d.getString("routeNo");
                String name = d.getString("routeName");
                String coll = d.getString("collector");
                String pay = d.getString("payload");
                if (no == null || pay == null) return null;
                return new RouteQR(no, name == null ? "" : name, coll == null ? "" : coll, pay);
            } catch (Exception e) { return null; }
        }
    }

    class LineChartView extends View {
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        public LineChartView(Context c){super(c);}
        protected void onDraw(Canvas c){
            super.onDraw(c);
            int w=getWidth(),h=getHeight();
            int left=dp(48), right=dp(18), top=dp(18), bottom=dp(46);
            int cw=w-left-right,ch=h-top-bottom;
            ArrayList<CustomerChartPoint> chartSource = currentPage.equals("olddata") ? oldCustomerChartPoints : customerChartPoints;
            if(chartSource.isEmpty()){
                p.setColor(C_MUTED); p.setTextSize(dp(14)); p.setFakeBoldText(true);
                c.drawText("No route data", dp(20), dp(55), p); p.setFakeBoldText(false);
                return;
            }
            int max=100;
            for(CustomerChartPoint pt: chartSource) if(pt.kg>max) max=pt.kg;
            max=Math.max(100, ((max + 49) / 50) * 50);

            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(12,0,217,255));
            c.drawRoundRect(left,top,w-right,h-bottom,dp(10),dp(10),p);

            p.setStrokeWidth(1); p.setTextSize(dp(11));
            for(int i=0;i<=4;i++){
                float y=top+ch*i/4f;
                p.setColor(Color.argb(36,120,180,220)); c.drawLine(left,y,w-right,y,p);
                p.setColor(Color.rgb(159,186,208));
                int v=max - (max*i/4);
                c.drawText(String.valueOf(v), dp(8), y+dp(4), p);
            }

            p.setColor(C_CYAN); p.setTextSize(dp(12)); p.setFakeBoldText(true);
            c.drawText("Kg", dp(8), dp(13), p); p.setFakeBoldText(false);

            int count=Math.min(chartSource.size(), 18);
            float gap = count <= 1 ? cw : cw/(float)(count-1);
            Path path=new Path(), area=new Path();
            for(int i=0;i<count;i++){
                CustomerChartPoint pt=chartSource.get(i);
                float x=left + (count<=1 ? cw/2f : gap*i);
                float y=top+ch-(pt.kg/(float)max)*ch;
                if(i==0){path.moveTo(x,y); area.moveTo(x,y);} else {path.lineTo(x,y); area.lineTo(x,y);}            
            }
            area.lineTo(left+(count<=1?cw/2f:gap*(count-1)), h-bottom); area.lineTo(left, h-bottom); area.close();
            p.setShader(new LinearGradient(0,top,0,h-bottom,Color.argb(88,28,255,139),Color.argb(8,0,217,255),Shader.TileMode.CLAMP));
            c.drawPath(area,p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(4)); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(C_GREEN); p.setShadowLayer(dp(9),0,0,C_GREEN); c.drawPath(path,p); p.clearShadowLayer();

            p.setStyle(Paint.Style.FILL); p.setTextSize(dp(10));
            int labelStep = count > 10 ? 2 : 1;
            for(int i=0;i<count;i++){
                CustomerChartPoint pt=chartSource.get(i);
                float x=left + (count<=1 ? cw/2f : gap*i);
                float y=top+ch-(pt.kg/(float)max)*ch;
                p.setColor(i==count-1?C_GOLD:C_CYAN); c.drawCircle(x,y,dp(4),p);
                p.setColor(C_TEXT); p.setTextSize(dp(10)); c.drawText(String.valueOf(pt.kg), x-dp(7), y-dp(8), p);
                if(i % labelStep == 0 || i == count-1){
                    p.setColor(Color.rgb(199,217,231)); p.setTextSize(dp(10));
                    String lab=pt.customerNo == null || pt.customerNo.trim().isEmpty()?"-":pt.customerNo;
                    c.drawText(lab, x-dp(8), h-dp(18), p);
                }
            }
            p.setColor(C_CYAN); p.setTextSize(dp(12)); p.setFakeBoldText(true);
            c.drawText("Route No", left+cw/2f-dp(34), h-dp(2), p); p.setFakeBoldText(false);
        }
    }
    class BarChartView extends View {
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        public BarChartView(Context c){super(c);} 
        protected void onDraw(Canvas c){
            super.onDraw(c);
            int w=getWidth(),h=getHeight(); int left=dp(54),right=dp(58),top=dp(12),bottom=dp(32),cw=w-left-right,max=100;
            ArrayList<RouteCompare> barSource = currentPage.equals("olddata") ? oldCompareRoutes : compareRoutes;
            if(barSource.isEmpty()){ p.setColor(C_MUTED); p.setTextSize(dp(14)); c.drawText("No route data", dp(20), dp(50), p); return; }
            for(RouteCompare rr:barSource) if(rr.total>max) max=rr.total;
            max=Math.max(100, ((max + 99) / 100) * 100);
            int visibleBars = Math.min(barSource.size(), 20);
            float row=(h-top-bottom)/(float)visibleBars;
            float fill = visibleBars > 12 ? .88f : (visibleBars > 8 ? .82f : .72f);
            int bh=Math.max(dp(6), Math.min(dp(22),(int)(row*fill)));
            p.setTextSize(dp(11));
            for(int i=0;i<=4;i++){float x=left+cw*i/4f; p.setColor(Color.argb(22,120,180,220)); c.drawLine(x,top,x,h-bottom+dp(6),p); p.setColor(Color.rgb(159,186,208)); int val=(max*i/4); c.drawText(val>=1000?(val/1000)+"K":String.valueOf(val),x-dp(7),h-dp(8),p);} 
            for(int i=0;i<visibleBars;i++){RouteCompare r=barSource.get(i); float y=top+i*row+(row-bh)/2f; float bw=Math.min(cw, cw*r.total/(float)max); p.setColor(C_TEXT); p.setFakeBoldText(true); p.setTextSize(dp(12)); c.drawText(r.route, dp(5), y+bh-dp(1), p); p.setFakeBoldText(false); p.setColor(Color.argb(82,0,217,255)); c.drawRoundRect(left,y,left+cw,y+bh,dp(8),dp(8),p); int start=ColorUtils.mix(r.color, Color.WHITE, .04f); int end=ColorUtils.mix(r.color, Color.WHITE, .16f); p.setShader(new LinearGradient(left,0,left+Math.max(bw,1),0,start,end,Shader.TileMode.CLAMP)); p.setShadowLayer(dp(4),0,0,r.color); c.drawRoundRect(left,y,left+bw,y+bh,dp(8),dp(8),p); p.setShader(null); p.clearShadowLayer(); p.setColor(C_TEXT); p.setTextSize(dp(11)); c.drawText(fmtNum(r.total), left+bw+dp(8), y+bh, p);} 
        }
    }
    class FuturisticBackgroundDrawable extends Drawable { Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); public void draw(Canvas c){ int w=getBounds().width(),h=getBounds().height(); LinearGradient bg=new LinearGradient(0,0,0,h,Color.rgb(2,8,18),Color.rgb(6,23,46),Shader.TileMode.CLAMP); p.setShader(bg); c.drawRect(0,0,w,h,p); p.setShader(null); p.setColor(Color.argb(8,0,217,255)); for(int x=0;x<w;x+=dp(42)) c.drawLine(x,0,x,h,p); for(int y=0;y<h;y+=dp(42)) c.drawLine(0,y,w,y,p); RadialGradient rg=new RadialGradient(w/2f,0,Math.max(w,h)*.55f,Color.argb(50,0,217,255),Color.TRANSPARENT,Shader.TileMode.CLAMP); p.setShader(rg); c.drawRect(0,0,w,h,p); p.setShader(null);} public void setAlpha(int a){} public void setColorFilter(android.graphics.ColorFilter f){} public int getOpacity(){return PixelFormat.OPAQUE;} }
}
