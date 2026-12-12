package com.blog01.greenhouse.ui.search;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.databinding.ActivitySearchBinding;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Row;
import com.blog01.greenhouse.ui.common.RowAdapter;
import com.blog01.greenhouse.ui.common.SimpleTextWatcher;
import com.blog01.greenhouse.ui.common.StateView;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.ui.profile.UserProfileActivity;

import java.util.ArrayList;
import java.util.List;

/** "Search for People and Friends": asks the server for names or @usernames as you type. */
public class SearchActivity extends BaseActivity {
    private static final long DEBOUNCE_MS = 300;

    private ActivitySearchBinding b;
    private RowAdapter adapter;
    private String me;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable run = this::search;
    /** Counts searches so a slow, older answer can't replace a newer one. */
    private int generation;
    /** Loaded once per visit; null until then. */
    @Nullable private List<User> suggestions;

    public static Intent intent(@NonNull Context context) {
        return new Intent(context, SearchActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        me = requireUid();
        if (me == null) {
            return;
        }
        b = ActivitySearchBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);

        adapter = new RowAdapter(row -> UserProfileActivity.open(this, row.id, me), null, null);
        b.list.setAdapter(adapter);
        b.etSearch.addTextChangedListener(new SimpleTextWatcher(() -> {
            handler.removeCallbacks(run);
            handler.postDelayed(run, DEBOUNCE_MS);
        }));
        b.etSearch.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                Ui.hideKeyboard(v);
                searchNow();
                return true;
            }
            return false;
        });
        b.btnSearch.setOnClickListener(v -> {
            Ui.hideKeyboard(v);
            searchNow();
        });
        search();
    }

    private void searchNow() {
        handler.removeCallbacks(run);
        search();
    }

    private void search() {
        String query = Ui.text(b.etSearch).trim();
        int mine = ++generation;
        if (query.isEmpty()) {
            showSuggestions(mine);
            return;
        }
        b.suggestionsTitle.setVisibility(View.GONE);
        b.loading.setVisibility(View.VISIBLE);
        UserRepository.search(query, me).addOnCompleteListener(this, t -> {
            if (mine != generation) {
                return; // the query changed while this one was running
            }
            b.loading.setVisibility(View.GONE);
            if (!t.isSuccessful()) {
                adapter.submitList(new ArrayList<>());
                Exception e = t.getException();
                StateView.error(b.state, e != null ? e.getMessage() : null, this::searchNow);
                return;
            }
            List<Row> rows = new ArrayList<>();
            for (User u : t.getResult()) {
                rows.add(Row.person(u.uid, u, u.displayName()));
            }
            adapter.submitList(rows);
            if (rows.isEmpty()) {
                StateView.empty(b.state, R.drawable.ic_search, R.string.no_people_found, 0);
            } else {
                StateView.hide(b.state);
            }
        });
    }

    /** Before a search: people you may know, or the search prompt if there are none. */
    private void showSuggestions(int mine) {
        if (suggestions != null) {
            showSuggestionRows(suggestions);
            return;
        }
        adapter.submitList(new ArrayList<>());
        StateView.hide(b.state);
        b.loading.setVisibility(View.VISIBLE);
        UserRepository.suggestions(me).addOnCompleteListener(this, t -> {
            suggestions = t.isSuccessful() ? t.getResult() : new ArrayList<>();
            if (mine == generation) {
                showSuggestionRows(suggestions);
            }
        });
    }

    private void showSuggestionRows(List<User> users) {
        b.loading.setVisibility(View.GONE);
        List<Row> rows = new ArrayList<>();
        for (User u : users) {
            rows.add(Row.person(u.uid, u, u.displayName()));
        }
        adapter.submitList(rows);
        b.suggestionsTitle.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
        if (rows.isEmpty()) {
            StateView.empty(b.state, R.drawable.ic_search, R.string.search_prompt, R.string.search_prompt_detail);
        } else {
            StateView.hide(b.state);
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(run);
        super.onDestroy();
    }
}
