package com.blog01.greenhouse.ui.post;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.PostRepository;
import com.blog01.greenhouse.databinding.ActivityListBinding;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.StateView;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.util.Hashtags;

import java.util.Collections;

/** Recent posts with one #hashtag. */
public class TagActivity extends BaseActivity {
    private static final String EXTRA_TAG = "tag";

    public static Intent intent(@NonNull Context context, @NonNull String tag) {
        return new Intent(context, TagActivity.class).putExtra(EXTRA_TAG, tag);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String me = requireUid();
        String tag = Hashtags.normalize(getIntent().getStringExtra(EXTRA_TAG));
        if (me == null || tag == null) {
            finish();
            return;
        }
        ActivityListBinding b = ActivityListBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        b.toolbar.setTitle("#" + tag);
        // Post cards carry their own 8dp margin, so the list adds the other 8dp of the 16dp inset.
        b.list.setPadding(b.list.getPaddingLeft(), Ui.dp(this, 8), b.list.getPaddingRight(), Ui.dp(this, 8));
        PostAdapter adapter = new PostAdapter(new PostActions(this, me, null), false);
        b.list.setAdapter(adapter);
        PostFeed.build(PostRepository.tagged(tag), me).observe(this, r -> {
            b.loading.setVisibility(View.GONE);
            if (r.data == null) {
                adapter.submitList(Collections.emptyList());
                StateView.error(b.state, r.error, null);
                return;
            }
            adapter.submitList(r.data);
            if (r.data.isEmpty()) {
                StateView.empty(b.state, R.drawable.ic_search, R.string.no_tagged_posts, 0);
            } else {
                StateView.hide(b.state);
            }
        });
    }
}
