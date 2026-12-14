object CloudChatRepository {
    const val PROJECT_URL: String = "https://irfvbjhnoodyrlvzeyok.supabase.co"
    const val ANON_KEY: String = "TWOJ-ANON-PUBLIC-KEY"

    fun isConfigured(): Boolean =
        PROJECT_URL.isNotBlank() && ANON_KEY.isNotBlank() && !ANON_KEY.contains("TWOJ-ANON")

    suspend fun fetchMessages(addictionType: AddictionType, currentUsername: String): List<ChatMessage>? {
        if (!isConfigured()) return null
        return withContext(Dispatchers.IO) {
            try {
                val room = URLEncoder.encode(addictionType.name.lowercase(Locale.getDefault()), "UTF-8")
                val url = URL("$PROJECT_URL/rest/v1/chat_messages?room=eq.$room&order=created_at.asc")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("apikey", ANON_KEY)
                    setRequestProperty("Authorization", "Bearer $ANON_KEY")
                }
                if (conn.responseCode !in 200..299) {
                    conn.disconnect()
                    return@withContext null
                }
                val rawBody = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                conn.disconnect()

                val jsonArray = JSONArray(rawBody)
                val parsed = mutableListOf<ChatMessage>()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.optJSONObject(i) ?: continue
                    val author = obj.optString("author", "Anonim")
                    val time = obj.optString("time", "Teraz")
                    val text = obj.optString("text", "")
                    if (text.isNotBlank()) {
                        parsed.add(
                            ChatMessage(
                                id = obj.optString("id", UUID.randomUUID().toString()),
                                author = author,
                                time = time,
                                text = text,
                                isMine = author == currentUsername
                            )
                        )
                    }
                }
                parsed
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun sendMessage(addictionType: AddictionType, message: ChatMessage): Boolean {
        if (!isConfigured()) return false
        return withContext(Dispatchers.IO) {
            try {
                val url = URL("$PROJECT_URL/rest/v1/chat_messages")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("apikey", ANON_KEY)
                    setRequestProperty("Authorization", "Bearer $ANON_KEY")
                }
                val payload = JSONObject().apply {
                    put("room", addictionType.name.lowercase(Locale.getDefault()))
                    put("author", message.author)
                    put("time", message.time)
                    put("text", message.text)
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }
                val ok = conn.responseCode in 200..299
                conn.disconnect()
                ok
            } catch (_: Exception) {
                false
            }
        }
    }
}
