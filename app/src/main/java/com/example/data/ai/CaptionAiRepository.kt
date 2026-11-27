package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.CaptionLanguage
import com.example.model.CaptionStyle
import com.example.model.Reel
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class GeneratedCaptionResult(
    val caption: String,
    val hashtags: List<String>,
    val visualSummary: String,
    val analyzedFramesCount: Int
)

class CaptionAiRepository(
    private val frameExtractor: VideoFrameExtractor
) {
    private val captionSchema = Schema.obj(
        properties = mapOf(
            "caption" to Schema.string(description = "Engaging Instagram Reel caption matching requested language and style, without hashtags inside"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "Relevant hashtags each starting with #"
            ),
            "visualSummary" to Schema.string(description = "Brief 1-sentence summary of the visual vibe or content detected")
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = captionSchema
                temperature = 0.85f
            }
        )
    }

    suspend fun generateCaptionForReel(
        reel: Reel,
        language: CaptionLanguage,
        style: CaptionStyle,
        hashtagCount: Int,
        recentCaptionsToAvoid: List<String>
    ): Result<GeneratedCaptionResult> {
        return try {
            val keyframes: List<Bitmap> = frameExtractor.extractKeyframesForAi(
                videoUri = reel.videoUri,
                thumbnailResKey = reel.thumbnailResKey
            )

            val languageInstruction = when (language) {
                CaptionLanguage.ENGLISH -> "Write the caption in natural, modern English."
                CaptionLanguage.HINDI -> "Write the caption in natural, conversational Hindi using Devanagari script (हिंदी). Keep hashtags in English or popular bilingual Romanized tags."
                CaptionLanguage.HINGLISH -> "Write the caption in relatable urban Hinglish (Hindi + English mix in Roman script)."
            }

            val avoidanceBlock = if (recentCaptionsToAvoid.isNotEmpty()) {
                val snippets = recentCaptionsToAvoid.take(5).mapIndexed { idx, cap ->
                    "${idx + 1}. ${cap.take(120)}"
                }.joinToString("\n")
                "CRITICAL ANTI-REPETITION RULE: Do NOT reuse opening hooks, phrasing, emojis, or structures from these recent captions:\n$snippets"
            } else {
                ""
            }

            val promptText = buildString {
                appendLine("You are an elite Instagram Reel social media strategist for InstaPilot AI.")
                appendLine("Generate a fresh, high-retention Instagram Reel caption and exactly $hashtagCount relevant hashtags.")
                appendLine("Reel Title: ${reel.title}")
                appendLine("Category: ${reel.category}")
                if (reel.description.isNotBlank()) {
                    appendLine("Creator Notes: ${reel.description}")
                }
                appendLine("Duration: ${reel.durationSec}s | File: ${reel.fileName}")
                appendLine("Style: ${style.displayName} (${style.hint})")
                appendLine("Language Requirement: $languageInstruction")
                if (keyframes.isNotEmpty()) {
                    appendLine("Attached are ${keyframes.size} extracted video frame(s). Reference the visual mood, objects, lighting, and setting you observe in the frames.")
                }
                appendLine(avoidanceBlock)
                appendLine("Ensure the caption ends with a subtle call-to-action (save/share/comment) and does NOT contain hashtags inside the caption string itself; place all #$hashtagCount hashtags cleanly in the hashtags array.")
            }

            val response = withTimeout(60_000L) {
                model.generateContent(
                    content {
                        keyframes.forEach { bitmap -> image(bitmap) }
                        text(promptText)
                    }
                )
            }

            val jsonText = response.text
                ?: return Result.failure(IllegalStateException("Gemini returned an empty response."))

            val parsed = JSONObject(jsonText)
            val caption = parsed.optString("caption").trim()
            val summary = parsed.optString("visualSummary").trim()
            val tagsArray = parsed.optJSONArray("hashtags")
            val hashtags = buildList {
                if (tagsArray != null) {
                    for (i in 0 until tagsArray.length()) {
                        val rawTag = tagsArray.optString(i).trim()
                        if (rawTag.isNotBlank()) {
                            add(if (rawTag.startsWith("#")) rawTag else "#$rawTag")
                        }
                    }
                }
            }.distinct().take(hashtagCount.coerceIn(3, 30))

            if (caption.isBlank()) {
                return Result.failure(IllegalStateException("Generated caption was blank."))
            }

            Result.success(
                GeneratedCaptionResult(
                    caption = caption,
                    hashtags = hashtags,
                    visualSummary = summary.ifBlank { "Analyzed ${keyframes.size} frame(s) + metadata" },
                    analyzedFramesCount = keyframes.size
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini caption generation timed out", e)
            Result.failure(Exception("AI generation timed out after 60 seconds. Please try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini caption generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "AI caption generation failed.", e))
        }
    }

    private companion object {
        const val TAG = "CaptionAiRepo"
    }
}
