package com.blog01.greenhouse.data;

import com.google.android.gms.tasks.Task;

/** Small helpers for chaining Firebase tasks. */
public final class Tasks2 {
    private Tasks2() {
    }

    /** Returns the task's result, rethrowing its failure inside a continuation. */
    public static <T> T result(Task<T> task) throws Exception {
        if (!task.isSuccessful()) {
            Exception e = task.getException();
            throw e != null ? e : new IllegalStateException("Request failed");
        }
        return task.getResult();
    }
}
