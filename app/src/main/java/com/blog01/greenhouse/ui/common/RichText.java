package com.blog01.greenhouse.ui.common;

import java.util.regex.Matcher;
import java.util.Locale;
import java.util.List;
import java.util.ArrayList;
import android.view.MotionEvent;
import android.util.Patterns;
import android.text.Spanned;
import android.text.Layout;
import android.net.Uri;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.annotation.SuppressLint;
import android.content.Context;
import android.text.SpannableString;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.AccountRepository;
import com.blog01.greenhouse.data.Db;
import com.blog01.greenhouse.ui.post.TagActivity;
import com.blog01.greenhouse.ui.profile.UserProfileActivity;
import com.blog01.greenhouse.util.Hashtags;
import com.blog01.greenhouse.util.Validators;

/**
 * Shows text with tappable #hashtags (open the tag's page), @mentions (open the profile) and
 * web links. Taps are handled here rather than by LinkMovementMethod, which would turn off the
 * "…" on shortened captions; the text is kept as plain styled text so it can still be cut short.
 */
public final class RichText {
    private RichText() {
    }

    @SuppressLint("ClickableViewAccessibility") // taps off a link still reach the view's own click
    public static void show(@NonNull TextView view, @Nullable CharSequence text) {
        view.setOnTouchListener(TAPS);
        if (text == null || text.length() == 0) {
            view.setText(text);
            return;
        }
        SpannableString s = new SpannableString(text);
        int color = ContextCompat.getColor(view.getContext(), R.color.tag_link);
        List<int[]> urls = new ArrayList<>();
        Matcher m = Patterns.WEB_URL.matcher(text);
        while (m.find()) {
            String url = m.group();
            // Plain words with a dot ("e.g") aren't links; real ones have a scheme or "www.".
            if (url.contains("://") || url.toLowerCase(Locale.ROOT).startsWith("www.")) {
                s.setSpan(new WebLink(color, url), m.start(), m.end(), SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                urls.add(new int[]{m.start(), m.end()});
            }
        }
        for (Hashtags.Token t : Hashtags.tokens(text)) {
            if (!inside(urls, t.start)) {
                s.setSpan(new Link(color, t), t.start, t.end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        view.setText(s, TextView.BufferType.NORMAL);
    }

    private static boolean inside(List<int[]> ranges, int at) {
        for (int[] r : ranges) {
            if (at >= r[0] && at < r[1]) {
                return true;
            }
        }
        return false;
    }

    /** Finds the link under a finger; a press that starts on a link is the link's alone. */
    private static final View.OnTouchListener TAPS = new View.OnTouchListener() {
        @Nullable private ClickableSpan pressed;

        // A link tap runs the link instead of the view's click (which would open the post);
        // other taps aren't consumed, so they still reach performClick as usual.
        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            TextView tv = (TextView) v;
            ClickableSpan span = spanAt(tv, e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressed = span;
                    return span != null;
                case MotionEvent.ACTION_UP:
                    boolean hit = pressed != null && pressed == span;
                    ClickableSpan was = pressed;
                    pressed = null;
                    if (hit) {
                        was.onClick(tv);
                        return true;
                    }
                    return was != null;
                case MotionEvent.ACTION_CANCEL:
                    boolean had = pressed != null;
                    pressed = null;
                    return had;
                default:
                    return pressed != null;
            }
        }
    };

    @Nullable
    private static ClickableSpan spanAt(TextView tv, MotionEvent e) {
        Layout layout = tv.getLayout();
        CharSequence text = tv.getText();
        if (layout == null || !(text instanceof Spanned)) {
            return null;
        }
        int x = (int) e.getX() - tv.getTotalPaddingLeft() + tv.getScrollX();
        int y = (int) e.getY() - tv.getTotalPaddingTop() + tv.getScrollY();
        if (y < 0 || y > layout.getHeight()) {
            return null;
        }
        int line = layout.getLineForVertical(y);
        if (x < layout.getLineLeft(line) || x > layout.getLineRight(line)) {
            return null;
        }
        int offset = layout.getOffsetForHorizontal(line, x);
        ClickableSpan[] spans = ((Spanned) text).getSpans(offset, offset, ClickableSpan.class);
        return spans.length > 0 ? spans[0] : null;
    }

    private static final class WebLink extends ClickableSpan {
        private final int color;
        private final String url;

        WebLink(int color, String url) {
            this.color = color;
            this.url = url;
        }

        @Override
        public void onClick(@NonNull View widget) {
            String target = url.contains("://") ? url : "https://" + url;
            try {
                widget.getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(target)));
            } catch (ActivityNotFoundException ignored) {
                // no browser
            }
        }

        @Override
        public void updateDrawState(@NonNull TextPaint paint) {
            paint.setColor(color);
            paint.setUnderlineText(true);
        }
    }

    private static final class Link extends ClickableSpan {
        private final int color;
        private final Hashtags.Token token;

        Link(int color, Hashtags.Token token) {
            this.color = color;
            this.token = token;
        }

        @Override
        public void onClick(@NonNull View widget) {
            Context c = widget.getContext();
            if (!token.mention) {
                c.startActivity(TagActivity.intent(c, token.name));
                return;
            }
            String me = AccountRepository.uid();
            if (me == null || !(c instanceof BaseActivity)) {
                return;
            }
            BaseActivity activity = (BaseActivity) c;
            Db.ref(Db.USERNAMES).child(Validators.usernameKey(token.name)).get()
                    .addOnSuccessListener(s -> {
                        Object uid = s.getValue();
                        if (uid instanceof String) {
                            UserProfileActivity.open(activity, (String) uid, me);
                        } else {
                            activity.showMessage(activity.getString(R.string.no_such_user, token.name));
                        }
                    })
                    .addOnFailureListener(activity::showError);
        }

        @Override
        public void updateDrawState(@NonNull TextPaint paint) {
            paint.setColor(color);
            paint.setUnderlineText(false);
        }
    }
}
