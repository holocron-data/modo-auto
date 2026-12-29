package com.google.mediapipe.tasks.core.logging;

import android.content.Context;

/** Reemplaza la de MediaPipe, que le manda estadísticas de uso a Google: esta no manda nada. */
public final class TasksStatsLoggerFactory {
    private TasksStatsLoggerFactory() {
    }

    public static TasksStatsLogger create(Context contexto, String tarea, String modo) {
        return TasksStatsDummyLogger.create(contexto, tarea, modo);
    }
}
