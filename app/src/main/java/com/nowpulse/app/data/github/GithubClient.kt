package com.nowpulse.app.data.github

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

/**
 * Minimal, dependency-light GitHub Actions REST client built on OkHttp + org.json.
 * Only the endpoints the CI watcher needs are implemented.
 */
class GithubClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {

    suspend fun latestRun(token: String, owner: String, repo: String): Result<WorkflowRun?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.github.com/repos/$owner/$repo/actions/runs?per_page=1"
                val body = get(url, token)
                val root = JSONObject(body)
                val runs = root.optJSONArray("workflow_runs") ?: JSONArray()
                if (runs.length() == 0) return@runCatching null
                parseRun(runs.getJSONObject(0))
            }
        }

    suspend fun runDetail(token: String, owner: String, repo: String, runId: Long): Result<RunDetail?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/jobs?per_page=20"
                val body = get(url, token)
                val root = JSONObject(body)
                val jobs = root.optJSONArray("jobs") ?: JSONArray()
                val steps = mutableListOf<JobStep>()
                for (i in 0 until jobs.length()) {
                    val job = jobs.getJSONObject(i)
                    val jobSteps = job.optJSONArray("steps") ?: continue
                    for (j in 0 until jobSteps.length()) {
                        val s = jobSteps.getJSONObject(j)
                        steps.add(
                            JobStep(
                                name = s.optString("name"),
                                status = s.optString("status"),
                                conclusion = s.optNullable("conclusion"),
                            )
                        )
                    }
                }
                // The latest run must be re-fetched for a consistent pairing; caller
                // passes the run it already has, so we return only steps here via a
                // lightweight wrapper built by the engine. Return a placeholder run.
                RunDetail(run = PLACEHOLDER, steps = steps)
            }
        }

    suspend fun detailFor(token: String, owner: String, repo: String, run: WorkflowRun): Result<RunDetail> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.github.com/repos/$owner/$repo/actions/runs/${run.id}/jobs?per_page=20"
                val body = get(url, token)
                val root = JSONObject(body)
                val jobs = root.optJSONArray("jobs") ?: JSONArray()
                val steps = mutableListOf<JobStep>()
                for (i in 0 until jobs.length()) {
                    val job = jobs.getJSONObject(i)
                    val jobSteps = job.optJSONArray("steps") ?: continue
                    for (j in 0 until jobSteps.length()) {
                        val s = jobSteps.getJSONObject(j)
                        steps.add(
                            JobStep(
                                name = s.optString("name"),
                                status = s.optString("status"),
                                conclusion = s.optNullable("conclusion"),
                            )
                        )
                    }
                }
                RunDetail(run = run, steps = steps)
            }
        }

    private fun get(url: String, token: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "NowPulse-Android")
            .get()
            .build()
        client.newCall(request).execute().use { response: Response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("GitHub API ${response.code}: ${body.take(200)}")
            }
            return body
        }
    }

    private fun parseRun(o: JSONObject): WorkflowRun {
        val headCommit = o.optJSONObject("head_commit")
        val message = headCommit?.optString("message")?.lineSequence()?.firstOrNull() ?: ""
        return WorkflowRun(
            id = o.optLong("id"),
            name = o.optString("name"),
            displayTitle = o.optString("display_title").ifBlank { message },
            status = o.optString("status"),
            conclusion = o.optNullable("conclusion"),
            branch = o.optString("head_branch").ifBlank { null },
            htmlUrl = o.optString("html_url"),
            headSha = o.optString("head_sha").ifBlank { null },
            startedAtEpochMs = o.optNullable("run_started_at")?.let(::parseInstant),
        )
    }

    private fun parseInstant(iso: String): Long? = runCatching {
        OffsetDateTime.parse(iso).toInstant().toEpochMilli()
    }.getOrNull()

    private fun JSONObject.optNullable(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val v = optString(key)
        return v.ifBlank { null }
    }

    private companion object {
        // Only used by the convenience runDetail() overload; engines use detailFor().
        val PLACEHOLDER = WorkflowRun(0, "", "", "", null, null, "", null, null)
    }
}