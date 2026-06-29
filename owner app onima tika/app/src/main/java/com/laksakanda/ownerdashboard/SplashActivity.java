package com.laksakanda.ownerdashboard;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class SplashActivity extends Activity {
    private final int C_BG = Color.rgb(3, 9, 20);
    private final int C_CYAN = Color.rgb(0, 217, 255);
    private final int C_TEXT = Color.rgb(234, 247, 255);
    private Handler handler = new Handler(Looper.getMainLooper());
    private HudRingsView ringsView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(C_BG);
        getWindow().setNavigationBarColor(C_BG);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(new SplashBackgroundDrawable());
        setContentView(root);

        ringsView = new HudRingsView(this);
        root.addView(ringsView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        LinearLayout centerBox = new LinearLayout(this);
        centerBox.setOrientation(LinearLayout.VERTICAL);
        centerBox.setGravity(Gravity.CENTER);
        centerBox.setPadding(dp(24), dp(24), dp(24), dp(24));

        ImageView logo = new ImageView(this);
        logo.setImageResource(getResources().getIdentifier("vinds_logo_blue_clean_no_border", "drawable", getPackageName()));
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setAdjustViewBounds(true);
        logo.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        logo.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams logoOnlyLp = new LinearLayout.LayoutParams(dp(286), dp(148));
        centerBox.addView(logo, logoOnlyLp);

        TextView factoryName = new TextView(this);
        factoryName.setText("LAKSAKANDA TEA FACTORY");
        factoryName.setTextColor(C_TEXT);
        factoryName.setTextSize(20);
        factoryName.setGravity(Gravity.CENTER);
        factoryName.setLetterSpacing(0.08f);
        factoryName.setTypeface(Typeface.DEFAULT_BOLD);
        factoryName.setShadowLayer(18, 0, 0, Color.argb(210, 0, 217, 255));
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        nameLp.topMargin = dp(18);
        centerBox.addView(factoryName, nameLp);

        TextView welcome = new TextView(this);
        welcome.setText("Welcome • Owner Dashboard");
        welcome.setTextColor(Color.rgb(139, 200, 231));
        welcome.setTextSize(12);
        welcome.setGravity(Gravity.CENTER);
        welcome.setTypeface(Typeface.DEFAULT_BOLD);
        welcome.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams welcomeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        welcomeLp.topMargin = dp(8);
        centerBox.addView(welcome, welcomeLp);

        TextView loading = new TextView(this);
        loading.setText("SYSTEM LOADING...");
        loading.setTextColor(C_CYAN);
        loading.setTextSize(11);
        loading.setGravity(Gravity.CENTER);
        loading.setTypeface(Typeface.DEFAULT_BOLD);
        loading.setShadowLayer(10, 0, 0, Color.argb(220, 0, 217, 255));
        LinearLayout.LayoutParams loadLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        loadLp.topMargin = dp(28);
        centerBox.addView(loading, loadLp);

        FrameLayout.LayoutParams centerLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        centerLp.gravity = Gravity.CENTER;
        root.addView(centerBox, centerLp);

        playLogoAnimation(logo, factoryName, welcome, loading);

        handler.postDelayed(() -> {
            startActivity(new Intent(SplashActivity.this, MainActivity.class));
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            finish();
        }, 1500);
    }

    private void playLogoAnimation(View logo, View factoryName, View welcome, View loading) {
        logo.setScaleX(0.66f);
        logo.setScaleY(0.66f);
        logo.setAlpha(0f);
        factoryName.setAlpha(0f);
        welcome.setAlpha(0f);
        loading.setAlpha(0f);

        AnimatorSet logoSet = new AnimatorSet();
        logoSet.setInterpolator(new AccelerateDecelerateInterpolator());
        logoSet.setDuration(1350);
        logoSet.playTogether(
                ObjectAnimator.ofFloat(logo, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(logo, View.SCALE_X, 0.66f, 1.08f, 1f),
                ObjectAnimator.ofFloat(logo, View.SCALE_Y, 0.66f, 1.08f, 1f),
                ObjectAnimator.ofFloat(logo, View.ROTATION_Y, -22f, 0f)
        );
        logoSet.start();

        ObjectAnimator nameIn = ObjectAnimator.ofFloat(factoryName, View.ALPHA, 0f, 1f);
        nameIn.setStartDelay(620);
        nameIn.setDuration(650);
        nameIn.start();

        ObjectAnimator welcomeIn = ObjectAnimator.ofFloat(welcome, View.ALPHA, 0f, 1f);
        welcomeIn.setStartDelay(900);
        welcomeIn.setDuration(650);
        welcomeIn.start();

        ObjectAnimator loadingBlink = ObjectAnimator.ofFloat(loading, View.ALPHA, 0.15f, 1f, 0.35f, 1f);
        loadingBlink.setStartDelay(1180);
        loadingBlink.setDuration(1250);
        loadingBlink.start();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    public static class HudRingsView extends View {
        private Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float phase = 0f;

        public HudRingsView(android.content.Context context) {
            super(context);
            ringPaint.setStyle(Paint.Style.STROKE);
            tickPaint.setStyle(Paint.Style.STROKE);
            dotPaint.setStyle(Paint.Style.FILL);

            ValueAnimator animator = ValueAnimator.ofFloat(0f, 360f);
            animator.setDuration(4200);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new android.view.animation.LinearInterpolator());
            animator.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f - dpLocal(44);
            float base = Math.min(getWidth(), getHeight()) * 0.24f;

            ringPaint.setStrokeWidth(dpLocal(1.2f));
            ringPaint.setColor(Color.argb(70, 0, 217, 255));
            canvas.drawCircle(cx, cy, base, ringPaint);

            ringPaint.setStrokeWidth(dpLocal(2.2f));
            ringPaint.setColor(Color.argb(110, 0, 217, 255));
            RectF r1 = new RectF(cx - base * 1.22f, cy - base * 1.22f, cx + base * 1.22f, cy + base * 1.22f);
            canvas.drawArc(r1, phase, 86, false, ringPaint);
            canvas.drawArc(r1, phase + 180, 62, false, ringPaint);

            ringPaint.setStrokeWidth(dpLocal(1.4f));
            ringPaint.setColor(Color.argb(55, 40, 244, 255));
            RectF r2 = new RectF(cx - base * 1.52f, cy - base * 1.52f, cx + base * 1.52f, cy + base * 1.52f);
            canvas.drawArc(r2, -phase * 0.55f, 130, false, ringPaint);
            canvas.drawArc(r2, -phase * 0.55f + 210, 72, false, ringPaint);

            tickPaint.setStrokeWidth(dpLocal(1f));
            tickPaint.setColor(Color.argb(70, 0, 217, 255));
            for (int i = 0; i < 36; i++) {
                double a = Math.toRadians(i * 10 + phase * 0.08f);
                float rOuter = base * 1.68f;
                float rInner = (i % 3 == 0) ? base * 1.58f : base * 1.63f;
                float x1 = cx + (float)Math.cos(a) * rInner;
                float y1 = cy + (float)Math.sin(a) * rInner;
                float x2 = cx + (float)Math.cos(a) * rOuter;
                float y2 = cy + (float)Math.sin(a) * rOuter;
                canvas.drawLine(x1, y1, x2, y2, tickPaint);
            }

            dotPaint.setColor(Color.argb(150, 28, 255, 139));
            double dotA = Math.toRadians(phase);
            canvas.drawCircle(cx + (float)Math.cos(dotA) * base * 1.22f,
                    cy + (float)Math.sin(dotA) * base * 1.22f,
                    dpLocal(3.4f), dotPaint);
        }

        private float dpLocal(float value) {
            return value * getResources().getDisplayMetrics().density;
        }
    }

    public class SplashBackgroundDrawable extends Drawable {
        private Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            LinearGradient bg = new LinearGradient(0, 0, 0, b.height(),
                    new int[]{Color.rgb(2, 8, 18), Color.rgb(6, 23, 46), Color.rgb(2, 8, 18)},
                    new float[]{0f, .58f, 1f}, Shader.TileMode.CLAMP);
            p.setShader(bg);
            canvas.drawRect(b, p);
            p.setShader(null);

            RadialGradient topGlow = new RadialGradient(b.centerX(), 0, b.width() * .72f,
                    Color.argb(56, 0, 217, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP);
            p.setShader(topGlow);
            canvas.drawRect(b, p);
            p.setShader(null);

            p.setColor(Color.argb(18, 0, 217, 255));
            p.setStrokeWidth(1f);
            int grid = 42;
            for (int x = 0; x < b.width(); x += grid) canvas.drawLine(x, 0, x, b.height(), p);
            for (int y = 0; y < b.height(); y += grid) canvas.drawLine(0, y, b.width(), y, p);
        }

        @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter colorFilter) { p.setColorFilter(colorFilter); }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}
