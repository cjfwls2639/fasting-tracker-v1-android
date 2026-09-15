package com.github.cjfwls2639.fastingtracker.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.github.cjfwls2639.fastingtracker.R

class FastingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(
            context,
            appWidgetManager,
            appWidgetIds
        )

        updateWidget(
            context = context,
            status = "현재 단식 중이 아닙니다",
            timer = "00:00:00"
        )
    }

    companion object {

        fun updateWidget(
            context: Context,
            status: String,
            timer: String
        ) {
            val appWidgetManager =
                AppWidgetManager.getInstance(context)

            val componentName =
                ComponentName(
                    context,
                    FastingWidgetProvider::class.java
                )

            val views =
                RemoteViews(
                    context.packageName,
                    R.layout.widget_fasting
                )

            views.setTextViewText(
                R.id.widget_status,
                status
            )

            views.setTextViewText(
                R.id.widget_timer,
                timer
            )

            appWidgetManager.updateAppWidget(
                componentName,
                views
            )
        }
    }
}