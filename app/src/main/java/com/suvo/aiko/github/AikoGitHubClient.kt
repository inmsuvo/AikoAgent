package com.suvo.aiko.github

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class AikoGitHubAccount(
    val login: String,
    val id: Long,
    val name: String,
    val htmlUrl: String,
    val publicRepos: Int,
    val followers: Int
)

data class AikoGitHubRepo(
    val fullName: String,
    val name: String,
    val owner: String,
    val description: String,
    val isPrivate: Boolean,
    val htmlUrl: String,
    val defaultBranch: String,
    val stars: Int,
    val language: String
)

object AikoGitHubClient {

    private const val API_ROOT = "https://api.github.com"

    fun getAccount(token: String): Result<AikoGitHubAccount> = runCatching {
        val body = requestJson("$API_ROOT/user", token)
        val obj = JSONObject(body)
        AikoGitHubAccount(
            login = obj.optString("login"),
            id = obj.optLong("id"),
            name = obj.optString("name"),
            htmlUrl = obj.optString("html_url"),
            publicRepos = obj.optInt("public_repos"),
            followers = obj.optInt("followers")
        )
    }

    fun listRepos(token: String, perPage: Int = 30): Result<List<AikoGitHubRepo>> = runCatching {
        val limit = perPage.coerceIn(1, 100)
        val body = requestJson("$API_ROOT/user/repos?sort=updated&per_page=$limit", token)
        val arr = JSONArray(body)
        val out = ArrayList<AikoGitHubRepo>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val ownerObj = obj.optJSONObject("owner")
            out += AikoGitHubRepo(
                fullName = obj.optString("full_name"),
                name = obj.optString("name"),
                owner = ownerObj?.optString("login").orEmpty(),
                description = obj.optString("description"),
                isPrivate = obj.optBoolean("private"),
                htmlUrl = obj.optString("html_url"),
                defaultBranch = obj.optString("default_branch", "main"),
                stars = obj.optInt("stargazers_count"),
                language = obj.optString("language")
            )
        }
        out
    }

    private fun requestJson(url: String, token: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "Aiko-Android")
            if (token.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
            }
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            if (code !in 200..299) {
                error("GitHub API HTTP $code: ${text.take(200)}")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }
}
