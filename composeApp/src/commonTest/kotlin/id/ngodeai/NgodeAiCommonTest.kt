package id.ngodeai

import id.ngodeai.data.NgodeConfigWriter
import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.util.MdBlock
import id.ngodeai.util.MdSpan
import id.ngodeai.util.MarkdownParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NgodeAiCommonTest {

    // ---------- markdown golden ----------

    @Test
    fun markdown_fencedCode_keepsNewlines() {
        val blocks = MarkdownParser.parse("```js\nconst a = 1;\nrun(a);\n```")
        val code = blocks.filterIsInstance<MdBlock.CodeFence>().single()
        assertEquals("js", code.lang)
        assertTrue(code.code.contains("const a = 1;") && code.code.contains("run(a);"))
    }

    @Test
    fun markdown_mixedDocument() {
        val blocks = MarkdownParser.parse("# Judul\n\nparagraf **tebal** dan *miring* dan `kode`\n\n- satu\n- dua")
        assertEquals(4, blocks.size)
        assertEquals(MdBlock.Heading(1, "Judul"), blocks[0])
        val p = blocks[1] as MdBlock.Paragraph
        assertEquals(
            listOf(MdSpan.Plain("paragraf "), MdSpan.Bold("tebal"), MdSpan.Plain(" dan "), MdSpan.Italic("miring"), MdSpan.Plain(" dan "), MdSpan.Code("kode")),
            p.spans,
        )
        assertEquals(listOf("satu", "dua"), blocks.drop(2).filterIsInstance<MdBlock.ListItem>().map { it.spans.first().let { s -> (s as MdSpan.Plain).text } })
    }

    // ---------- klasifikasi free/paid (data asli ngodeai.net) ----------

    @Test
    fun freeDetection_fromApiShape() {
        val api = id.ngodeai.data.GatewayApi(kotlinx.coroutines.runBlocking { io.ktor.client.HttpClient() })
        val body = """{"data":[
            {"id":"m/free-one","name":"Free One","plan_class":"lite","route_tier":"shared","status":"active","context_window":32768,"pricing_usd":{"input":0,"output":0}},
            {"id":"m/paid-one:free","name":"Paid One Free","plan_class":"standard","status":"active","pricing_usd":{"input":2.5,"output":10}},
            {"id":"m/paid-two","name":"Paid Two","plan_class":"premium","status":"active","pricing_usd":{"input":3,"output":15}}
        ]}"""
        val models = api.parseModels(body)
        assertEquals(listOf(true, true, false), models.map { it.free }) // :free suffix juga free
        assertEquals(32768, models[0].ctx)
        assertEquals("premium", models[2].plan)
    }

    // ---------- config writer ----------

    @Test
    fun config_ngodeaiProvider_mapsToCustom() {
        val json = NgodeConfigWriter.build(NgodeSettings(provider = "ngodeai", ngodeaiApiKey = "k1", model = "ngodeai/deepseek-v4-pro"))
        assertTrue(json!!.contains("\"custom\""))
        assertTrue(json.contains(NgodeConfigWriter.NGODEAI_BASE_URL))
        assertTrue(json.contains("ngodeai/deepseek-v4-pro"))
        assertTrue(json.contains("autoCompact"))
    }

    @Test
    fun config_customProvider_usesUserBaseUrl() {
        val json = NgodeConfigWriter.build(NgodeSettings(provider = "custom", customApiKey = "k2", customBaseUrl = "https://api.example.com/v1/", model = "gpt-x"))
        assertTrue(json!!.contains("https://api.example.com/v1")) // trailing slash dibuang
        assertTrue(json.contains("gpt-x"))
    }

    @Test
    fun config_blankKey_returnsNull() {
        assertEquals(null, NgodeConfigWriter.build(NgodeSettings(provider = "ngodeai", ngodeaiApiKey = "")))
        assertEquals(null, NgodeConfigWriter.build(NgodeSettings(provider = "custom", customApiKey = "k", customBaseUrl = "")))
    }
}
