package com.blog01.greenhouse.ui.chat;

import java.util.Collections;
import java.util.Set;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.model.Message;
import com.blog01.greenhouse.ui.common.Images;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.util.TimeText;

import java.util.Objects;

/**
 * Chat bubbles: yours on the right, theirs on the left. Messages sent in a row are grouped
 * (tight spacing, tail on the last one), each new day gets a label, and times show after a pause.
 */
final class MessageAdapter extends ListAdapter<Message, MessageAdapter.VH> {
    private static final int IN = 0;
    private static final int OUT = 1;
    private static final long GAP = 10 * DateUtils.MINUTE_IN_MILLIS;
    private final String me;
    private final PhotoTap onPhoto;
    /** When the other person last looked at the chat; shows "Seen" under your last message. */
    private long seenAt;
    /** Your messages not yet confirmed by the server. */
    private Set<String> pending = Collections.emptySet();

    interface PhotoTap {
        void open(@NonNull Message message, @NonNull ImageView view);
    }

    MessageAdapter(String me, PhotoTap onPhoto) {
        super(new DiffUtil.ItemCallback<>() {
            @Override
            public boolean areItemsTheSame(@NonNull Message a, @NonNull Message b) {
                return Objects.equals(a.key, b.key);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Message a, @NonNull Message b) {
                return a.equals(b);
            }
        });
        this.me = me;
        this.onPhoto = onPhoto;
    }

    void setSeenAt(long seenAt) {
        if (seenAt != this.seenAt) {
            this.seenAt = seenAt;
            if (getItemCount() > 0) {
                notifyItemChanged(getItemCount() - 1);
            }
        }
    }

    void setPending(@NonNull Set<String> keys) {
        Set<String> before = pending;
        pending = keys;
        for (int i = 0; i < getItemCount(); i++) {
            String k = getItem(i).key;
            if (before.contains(k) != keys.contains(k)) {
                notifyItemChanged(i);
            }
        }
    }

    @Override
    public int getItemViewType(int position) {
        return me.equals(getItem(position).from) ? OUT : IN;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(viewType == OUT ? R.layout.item_message_out : R.layout.item_message_in, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Message m = getItem(position);
        boolean isPhoto = m.image != null && m.text == null;
        Ui.visible(h.text, !isPhoto);
        Ui.visible(h.photo, isPhoto);
        h.text.setText(m.text);
        if (isPhoto) {
            Ui.roundCorners(h.photo, h.itemView.getResources().getDimension(R.dimen.corner_medium));
            Images.photo(h.photo, m.image, false);
            h.photo.setOnClickListener(v -> onPhoto.open(m, h.photo));
        }
        Message prev = position > 0 ? getItem(position - 1) : null;
        Message next = position < getItemCount() - 1 ? getItem(position + 1) : null;

        boolean newDay = m.timestamp > 0 && (prev == null || !TimeText.sameDay(prev.timestamp, m.timestamp));
        Ui.visible(h.day, newDay);
        if (newDay) {
            h.day.setText(TimeText.day(h.itemView.getContext(), m.timestamp));
        }
        boolean joinsPrev = !newDay && continues(prev, m);
        boolean joinsNext = next != null && continues(m, next) && TimeText.sameDay(m.timestamp, next.timestamp);
        float d = h.itemView.getResources().getDisplayMetrics().density;
        h.itemView.setPadding(h.itemView.getPaddingLeft(), (int) ((joinsPrev ? 1 : 6) * d),
                h.itemView.getPaddingRight(), (int) (1 * d));
        boolean out = getItemViewType(position) == OUT;
        // Only the last bubble of a run gets the tail corner.
        h.text.setBackgroundResource(joinsNext ? (out ? R.drawable.bubble_out_mid : R.drawable.bubble_in_mid)
                : (out ? R.drawable.bubble_out : R.drawable.bubble_in));

        boolean last = next == null;
        boolean gapAfter = !last && next.timestamp - m.timestamp > GAP;
        boolean sending = out && pending.contains(m.key);
        boolean showTime = sending || ((last || gapAfter) && m.timestamp > 0);
        Ui.visible(h.time, showTime);
        if (sending) {
            h.time.setText(R.string.sending);
        } else if (showTime) {
            String time = DateUtils.formatDateTime(h.itemView.getContext(), m.timestamp,
                    DateUtils.isToday(m.timestamp) ? DateUtils.FORMAT_SHOW_TIME
                            : DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH);
            boolean seen = last && out && seenAt >= m.timestamp;
            h.time.setText(seen ? h.itemView.getContext().getString(R.string.seen_at, time) : time);
        }
    }

    /** Same sender, within a few minutes. */
    static boolean continues(@Nullable Message a, @NonNull Message b) {
        return a != null && Objects.equals(a.from, b.from) && b.timestamp - a.timestamp < GAP;
    }

    static final class VH extends RecyclerView.ViewHolder {
        final TextView text;
        final TextView time;
        final TextView day;
        final ImageView photo;

        VH(View v) {
            super(v);
            text = v.findViewById(R.id.text);
            time = v.findViewById(R.id.time);
            day = v.findViewById(R.id.day);
            photo = v.findViewById(R.id.photo);
        }
    }
}
