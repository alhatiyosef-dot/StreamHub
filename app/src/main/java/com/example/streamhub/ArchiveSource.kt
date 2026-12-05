package com.example.streamhub

import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder

// مصدر قانوني: أفلام الملكية العامة من Internet Archive
object ArchiveSource {
    val genres = linkedMapOf(
        "أرشيف: أكشن" to "action",
        "أرشيف: دراما" to "drama",
        "أرشيف: خيال علمي" to "science fiction",
        "أرشيف: كوميديا" to "comedy",
        "أرشيف: رعب" to "horror"
    )

    fun search(subject: String, label: String): List<Channel> {
        val q = "collection:feature_films AND mediatype:movies AND subject:\"$subject\""
        val url = "https://archive.org/advancedsearch.php?q=" + URLEncoder.encode(q, "UTF-8") +
            "&fl%5B%5D=identifier&fl%5B%5D=title&sort%5B%5D=downloads+desc&rows=60&output=json"
        val docs = JSONObject(URL(url).readText()).getJSONObject("response").getJSONArray("docs")
        val out = mutableListOf<Channel>()
        for (i in 0 until docs.length()) {
            val d = docs.getJSONObject(i)
            val id = d.getString("identifier")
            out.add(Channel(d.optString("title", id), "archive:$id", label))
        }
        return out
    }

    fun resolve(id: String): String? {
        val files = JSONObject(URL("https://archive.org/metadata/$id").readText()).getJSONArray("files")
        var best: String? = null
        for (i in 0 until files.length()) {
            val name = files.getJSONObject(i).optString("name")
            if (name.endsWith(".mp4", true)) { best = name; break }
        }
        return best?.let {
            "https://archive.org/download/$id/" + URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
    }
}
