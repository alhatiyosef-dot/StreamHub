package com.example.streamhub

data class Channel(val name: String, val url: String, val group: String)

object M3uParser {
    private val groupRe = Regex("group-title=\"([^\"]*)\"")

    fun parse(text: String): List<Channel> {
        val out = mutableListOf<Channel>()
        var name = ""
        var group = "عام"
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF")) {
                group = groupRe.find(line)?.groupValues?.get(1)?.ifBlank { null } ?: "عام"
                name = line.substringAfterLast(",").trim().ifBlank { "بدون اسم" }
            } else if (line.isNotEmpty() && !line.startsWith("#")) {
                out.add(Channel(name.ifBlank { line }, line, group))
                name = ""
                group = "عام"
            }
        }
        return out
    }

    // قائمة تجريبية قانونية (بثوث اختبار عامة). استبدلها برابط M3U من مصدر مرخّص.
    val sample = """
#EXTM3U
#EXTINF:-1 group-title="خيال علمي",Big Buck Bunny (Test)
https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8
#EXTINF:-1 group-title="أكشن",Apple Bipbop (Test)
https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8
""".trimIndent()
}
