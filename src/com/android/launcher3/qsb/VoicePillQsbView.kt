/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.launcher3.qsb

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import com.android.launcher3.R
import com.android.launcher3.Reorderable
import com.android.launcher3.util.HorizontalInsettableView
import com.android.launcher3.util.MultiTranslateDelegate

/**
 * Native Material You voice entry-point pill hosted in Launcher3's hotseat QSB slot.
 *
 * Has zero compile-time dependency on any specific assistant package: it invokes the active system
 * assistant via [Activity.showAssist] and falls back to [Intent.ACTION_VOICE_ASSIST] /
 * [Intent.ACTION_ASSIST].
 */
class VoicePillQsbView(context: Context) :
    FrameLayout(context), HorizontalInsettableView, Reorderable {

    override val translateDelegate: MultiTranslateDelegate = MultiTranslateDelegate(this)

    override var reorderBounceScale: Float = 1f
        set(value) {
            field = value
            scaleX = value
            scaleY = value
        }

    private var horizontalInsetFraction: Float = 0f
    private val pillContainer: View

    init {
        id = R.id.search_container_hotseat
        layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        contentDescription = context.getString(R.string.voice_pill_content_description)
        clipChildren = false
        clipToPadding = false

        val verticalPad = (6f * resources.displayMetrics.density).toInt()
        setPadding(0, verticalPad, 0, verticalPad)

        LayoutInflater.from(context).inflate(R.layout.voice_pill_qsb, this, true)
        pillContainer = findViewById(R.id.voice_pill_container)
        pillContainer.contentDescription = contentDescription
        pillContainer.setOnClickListener { triggerVoiceAssist() }
    }

    override fun setHorizontalInsets(insetPercentage: Float) {
        horizontalInsetFraction = insetPercentage.coerceIn(0f, 0.45f)
        applyHorizontalInsets(measuredWidth)
    }

    override fun getHorizontalInsets(): Float = horizontalInsetFraction

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w != oldw) {
            applyHorizontalInsets(w)
        }
    }

    private fun applyHorizontalInsets(widthPx: Int) {
        val horizontalPad = (widthPx * horizontalInsetFraction).toInt()
        setPadding(horizontalPad, paddingTop, horizontalPad, paddingBottom)
    }

    private fun triggerVoiceAssist() {
        val assistArgs = Bundle().apply {
            putString(EXTRA_ENTRY_POINT, ENTRY_POINT_HOME_PILL)
        }
        val activity = findActivity(context)
        if (activity != null) {
            try {
                if (activity.showAssist(assistArgs)) {
                    return
                }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Activity.showAssist failed; falling back to intent", e)
            }
        }

        val voiceAssistIntent = Intent(Intent.ACTION_VOICE_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(EXTRA_ENTRY_POINT, ENTRY_POINT_HOME_PILL)
        }
        if (startAssistIntent(voiceAssistIntent)) {
            return
        }

        val assistIntent = Intent(Intent.ACTION_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(EXTRA_ENTRY_POINT, ENTRY_POINT_HOME_PILL)
        }
        if (!startAssistIntent(assistIntent)) {
            Log.w(TAG, "No voice assistant handler available for home screen voice pill")
        }
    }

    private fun startAssistIntent(intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to launch assist intent ${intent.action}", e)
            false
        }
    }

    private fun findActivity(ctx: Context?): Activity? {
        var current = ctx
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return current as? Activity
    }

    companion object {
        private const val TAG = "VoicePillQsbView"
        private const val EXTRA_ENTRY_POINT = "android.intent.extra.ASSIST_CONTEXT_ENTRY_POINT"
        private const val ENTRY_POINT_HOME_PILL = "launcher_home_voice_pill"
    }
}
