package com.blog01.greenhouse.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

/**
 * A database query as LiveData: listens only while observed by an active
 * lifecycle, so screens never leak listeners.
 */
public class FirebaseLiveData extends LiveData<FirebaseLiveData.Result> {

    /** Either a snapshot or the error that stopped the query. */
    public static final class Result {
        public final DataSnapshot snapshot;
        public final DatabaseError error;

        Result(DataSnapshot snapshot, DatabaseError error) {
            this.snapshot = snapshot;
            this.error = error;
        }
    }

    private final Query query;
    private final ValueEventListener listener = new ValueEventListener() {
        @Override
        public void onDataChange(@NonNull DataSnapshot snapshot) {
            setValue(new Result(snapshot, null));
        }

        @Override
        public void onCancelled(@NonNull DatabaseError error) {
            setValue(new Result(null, error));
        }
    };

    public FirebaseLiveData(@NonNull Query query) {
        this.query = query;
    }

    @Override
    protected void onActive() {
        query.addValueEventListener(listener);
    }

    @Override
    protected void onInactive() {
        query.removeEventListener(listener);
    }

    /** Re-reads the query (used by pull-to-refresh). */
    public void refresh() {
        if (hasActiveObservers()) {
            query.removeEventListener(listener);
            query.addValueEventListener(listener);
        }
    }
}
