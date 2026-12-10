package lol.xmusya.chromatok;
// Из ttcuz (автор tremorttcuz), перенесено в ChromaTok с разрешения автора.

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import android.view.animation.PathInterpolator;

/** Respect the phone's animation scale, including disabled motion. */
final class Motion {
    static final PathInterpolator OUT = new PathInterpolator(.25f, 1f, .5f, 1f);
    static final PathInterpolator IN = new PathInterpolator(.3f, 0f, .8f, .15f);
    static final PathInterpolator BOTH = new PathInterpolator(.4f, 0f, .2f, 1f);
    static final PathInterpolator EMPHASIZED = new PathInterpolator(.05f, .7f, .1f, 1f);

    private Motion() {}

    /** A duration as the mod's animations are set: as it is for now (2.4 adds the speeds with the animations). */
    static long time(long millis) { return millis; }

    static boolean haptics() {
        Context context = Margy.context();
        return context != null && context.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE)
                .getBoolean("motion_haptics", false);
    }

    /** A small press response keeps the original click and scrolling intact. */
    static void press(android.view.View view) {
        view.setFocusable(true);
        touch(view);
        android.graphics.drawable.Drawable base = view.getBackground();
        if (base instanceof android.graphics.drawable.RippleDrawable) return;
        if (base == null) base = new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT);
        view.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((Accent.colour() & 0xFFFFFF) | 0x22000000),
                base, new android.graphics.drawable.ColorDrawable(android.graphics.Color.WHITE)));
    }

    /** Non-consuming feedback: scrolling cancels it, and the original click still runs. */
    static void touch(android.view.View view) {
        view.setOnTouchListener((target,event) -> {
            if (Design.glass()) {
                GlassOptics.viewTouchX=target.getWidth()>0 ? event.getX()/target.getWidth()*2f-1f : 0;
                GlassOptics.viewTouchY=target.getHeight()>0 ? event.getY()/target.getHeight()*2f-1f : 0;
            }
            int action=event.getActionMasked();
            if(action==android.view.MotionEvent.ACTION_DOWN || action==android.view.MotionEvent.ACTION_UP
                    || action==android.view.MotionEvent.ACTION_CANCEL) {
                boolean down=action==android.view.MotionEvent.ACTION_DOWN && target.isEnabled() && target.isClickable() && enabled(target.getContext());
                float scale=down ? Design.style().press : 1f;
                target.animate().scaleX(scale).scaleY(scale)
                        .setDuration(down ? 110L : (Design.glass() ? 340L : 140L))
                        .setInterpolator(Design.glass() ? new android.view.animation.OvershootInterpolator(.85f)
                                : new android.view.animation.PathInterpolator(0.2f,0f,0f,1f)).start();
            }
            return false;
        });
    }
    static void change(android.view.View view) {
        if(!enabled(view.getContext()))return;
        view.setAlpha(0.65f);view.animate().alpha(1f).setDuration(140L).start();
    }
    /** Finish the outgoing page before entering the selected section. */
    static void navigate(android.view.View view,float direction,Runnable replace) {
        view.animate().withEndAction(null).cancel();
        if(!enabled(view.getContext())){replace.run();return;}
        view.animate().alpha(0f).translationX(-direction*28*view.getResources().getDisplayMetrics().density)
                .setDuration(110L).setInterpolator(IN).withEndAction(() -> {replace.run();enter(view,direction);}).start();
    }

    /** Section navigation has one short directional transition, never per-row delays. */
    static void enter(android.view.View view, float direction) {
        view.animate().withEndAction(null).cancel();
        if (!enabled(view.getContext())) { view.setAlpha(1f); view.setTranslationX(0f); return; }
        view.setAlpha(0f);
        view.setTranslationX(direction * 36 * view.getResources().getDisplayMetrics().density);
        view.animate().alpha(1f).translationX(0f).setDuration(340L).setInterpolator(EMPHASIZED).start();
    }

    /** Begin below the measured surface, then settle without overshoot. */
    static Runnable rise(android.view.View view) {
        view.animate().withEndAction(null).cancel();
        if (!enabled(view.getContext())) {
            view.setAlpha(1f); view.setTranslationY(0f); return null;
        }
        view.setAlpha(0f);
        Runnable start = () -> {
            if (!view.isAttachedToWindow()) return;
            view.setTranslationY(Design.fluent()?8*view.getResources().getDisplayMetrics().density:Math.max(view.getHeight(), 1));
            view.animate().alpha(1f).translationY(0f).setDuration(Design.fluent()?180L:280L)
                    .setInterpolator(new android.view.animation.PathInterpolator(0.2f,0f,0f,1f))
                    .start();
        };
        view.post(start);
        return start;
    }

    static boolean enabled(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= 26) return ValueAnimator.areAnimatorsEnabled();
            return Settings.Global.getFloat(context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        } catch (Throwable ignored) {
            return true;
        }
    }
}
