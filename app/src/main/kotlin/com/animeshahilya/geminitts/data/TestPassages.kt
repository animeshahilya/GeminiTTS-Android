package com.animeshahilya.geminitts.data

import java.util.Locale

/**
 * Rich, multi-sample voice test passages per language for in-app voice previewing and
 * "Next sample" cycling across conversational, literary, and number-rich phrasing.
 */
object TestPassages {

    private val BY_KEY: Map<String, List<String>> = mapOf(
        "en-gb" to listOf(
            "Good afternoon! Today's forecast brings bright intervals and a gentle coastal breeze.",
            "\"Mind the gap,\" the station announcer called out as the express train pulled up to platform four.",
            "Order #4082 ships on 14 May at 09:30 for £24.50 with free standard delivery."
        ),
        "en" to listOf(
            "Hello! This voice sounds natural, steady, and easy to follow even at brisk reading speeds.",
            "\"Hold on,\" Maya laughed, \"did the clock really just chime twelve times in the quiet hall?\"",
            "Flight 247 departs Gate B12 at 08:45 AM; total distance is 1,450 miles across three time zones."
        ),
        "hi" to listOf(
            "नमस्ते! यह आवाज़ तेज़ गति पर भी साफ़, स्वाभाविक और सुनने में आरामदायक लगती है।",
            "\"सुनो,\" आरव ने मुस्कुराकर कहा, \"क्या शाम की पहली ट्रेन ठीक समय पर आ जाएगी?\"",
            "ऑर्डर संख्या 4082 आज सुबह 09:30 बजे ₹1,250 में अगले स्टेशन पर पहुँचेगा।"
        ),
        "es-us" to listOf(
            "¡Hola! Esta voz suena clara, natural y fácil de seguir incluso a ritmos rápidos de lectura.",
            "\"¿Seguro que cerraste la puerta?\" preguntó Sofía mientras caía la tarde.",
            "El vuelo 318 sale de la puerta 14 a las 07:45 con destino a Ciudad de México."
        ),
        "es" to listOf(
            "¡Buenas tardes! Esta voz mantiene un ritmo claro y expresivo para libros y mensajes diarios.",
            "\"¡Qué sorpresa verte aquí!\" exclamó Lucía al cruzar la plaza mayor.",
            "El tren regional 512 partirá de la vía 6 a las 18:20 con 12 paradas intermedias."
        ),
        "fr-ca" to listOf(
            "Bonjour! Cette voix demeure fluide, claire et agréable à écouter toute la journée.",
            "\"Tu viens prendre un café?\" demanda Marc en ouvrant la porte sur la rue enneigée.",
            "Le vol 204 décolle à 10 h 15; la température extérieure est de -4 degrés Celsius."
        ),
        "fr" to listOf(
            "Bonjour ! Cette voix offre une diction nette et naturelle pour vos lectures quotidiennes.",
            "« Attendez un instant, » murmura Claire, « quelqu'un frappe doucement à la fenêtre. »",
            "Le train numéro 6210 arrive en gare à 14 h 35, voie 3, avec 240 kilomètres parcourus."
        ),
        "de" to listOf(
            "Guten Tag! Diese Stimme klingt klar, ruhig und angenehm – auch bei schneller Wiedergabe.",
            "„Warte kurz!“, rief Lukas lachend, „hast du wirklich den alten Schlüssel wiedergefunden?“",
            "Der ICE 784 fährt um 09:18 Uhr von Gleis 5 ab; die Fahrzeit beträgt 2 Stunden und 45 Minuten."
        ),
        "it" to listOf(
            "Buongiorno! Questa voce suona naturale, scorrevole e ben scandita in ogni frase.",
            "«Hai sentito quel suono?» chiese Marco guardando verso le colline illuminate.",
            "Il treno regionale 2314 parte dal binario 7 alle 16:40 con arrivo previsto alle 18:05."
        ),
        "pt" to listOf(
            "Olá! Esta voz tem entonação natural, clara e confortável para leituras longas ou rápidas.",
            "\"Espere um segundo,\" disse Helena, \"acho que o ônibus acabou de dobrar a esquina.\"",
            "O pedido 9104 será entregue hoje às 15:30 por R$ 48,90 com frete gratuito."
        ),
        "ru" to listOf(
            "Здравствуйте! Этот голос звучит чётко, естественно и легко воспринимается даже на высокой скорости.",
            "«Подожди секунду!» — сказала Анна, открывая старую книгу на нужной странице.",
            "Поезд номер 142 отправляется с третьего пути в 08:25 и прибывает в 14:50."
        ),
        "ja" to listOf(
            "こんにちは。この音声は速く再生しても聞き取りやすく、自然な抑揚で読み上げます。",
            "「ちょっと待って、」と美咲は笑った。「本当に今すぐ出発するつもりなの？」",
            "第305便は午前9時45分に8番ゲートから出発し、所要時間は約2時間15分です。"
        ),
        "ko" to listOf(
            "안녕하세요! 이 목소리는 빠르게 재생해도 또렷하고 자연스럽게 문장을 읽어 줍니다.",
            "\"잠깐만요,\" 지훈이 웃으며 말했다. \"방금 창밖에서 눈이 내리기 시작했어요.\"",
            "열차 번호 108호는 오전 08시 30분에 4번 승강장에서 출발해 2시간 10분 뒤에 도착합니다."
        ),
        "ar" to listOf(
            "مرحبًا! يتميز هذا الصوت بوضوح المخارج وسلاسة الإيقاع حتى عند سرعات القراءة العالية.",
            "«انتظر لحظة!» قال سامي مبتسمًا: «هل وصل القطار بالفعل إلى المحطة؟»",
            "تغادر الرحلة رقم 214 من البوابة 7 في الساعة 09:40 صباحًا ولمدة 3 ساعات."
        ),
        "da" to listOf(
            "Hej! Denne stemme lyder klar, rolig og let at følge selv ved hurtig oplæsning.",
            "\"Vent et øjeblik,\" sagde Sofie, \"jeg tror faktisk, solen bryder frem om lidt.\"",
            "Tog nummer 418 afgår fra spor 3 klokken 14:25 og ankommer efter 1 time og 40 minutter."
        ),
        "id" to listOf(
            "Halo! Suara ini terdengar jelas, alami, dan nyaman diikuti meski pada kecepatan baca tinggi.",
            "\"Tunggu sebentar,\" kata Rina sambil tersenyum, \"apakah kereta sore sudah tiba?\"",
            "Pesanan nomor 3075 dikirim pukul 09.15 dengan total biaya Rp45.000."
        ),
        "nob" to listOf(
            "Hei! Denne stemmen høres klar, naturlig og behagelig ut også ved høy lesehastighet.",
            "\"Vent litt,\" sa Ingrid og smilte, \"jeg tror toget akkurat rullet inn på perrongen.\"",
            "Tog 508 går fra spor 2 klokken 11:35 og tar omtrent 2 timer og 15 minutter."
        ),
        "nld" to listOf(
            "Hallo! Deze stem klinkt helder, natuurlijk en blijft prettig verstaanbaar op hoog tempo.",
            "\"Wacht even,\" lachte Lotte, \"ik geloof dat de brug net weer opengaat.\"",
            "Intercity 2140 vertrekt om 13:12 vanaf spoor 5 en arriveert na 48 minuten."
        ),
        "pol" to listOf(
            "Cześć! Ten głos brzmi naturalnie, wyraźnie i pozostaje czytelny nawet przy szybkim czytaniu.",
            "„Poczekaj chwilę!” — zawołał Marek, zamykając ciężką bramę ogrodu.",
            "Pociąg numer 1304 odjeżdża z peronu 2 o godzinie 10:45 i jedzie przez 2 godziny."
        ),
        "swe" to listOf(
            "Hej! Den här rösten låter tydlig, naturlig och är lätt att följa även i högt tempo.",
            "\"Vänta ett ögonblick,\" sa Erik, \"jag tror att färjan redan lägger till vid kajen.\"",
            "Tåg nummer 426 avgår från spår 4 klockan 15:20 och är framme om 55 minuter."
        ),
        "tur" to listOf(
            "Merhaba! Bu ses yüksek okuma hızlarında bile akıcı, doğal ve kolay anlaşılır bir ton sunar.",
            "\"Bir saniye bekle,\" diye gülümsedi Deniz, \"vapur birazdan iskeleye yanaşıyor.\"",
            "208 numaralı sefer saat 08:40'ta 3 numaralı perondan hareket edip 45 dakika sürecek."
        ),
        "ben" to listOf(
            "নমস্কার! এই কণ্ঠস্বর দ্রুত গতিতেও স্পষ্ট, স্বাভাবিক এবং শুনতে আরামদায়ক।",
            "\"একটু দাঁড়াও,\" অনিমেষ হেসে বলল, \"বৃষ্টিটা বোধহয় এবার থামবে।\"",
            "৪০৮২ নম্বর ট্রেনটি সকাল ০৯:৩০ মিনিটে ২ নম্বর প্ল্যাটফর্ম থেকে ছাড়বে।"
        ),
        "tam" to listOf(
            "வணக்கம்! இந்தக் குரல் வேகமாகப் படிக்கும்போதும் தெளிவாகவும் இயல்பாகவும் கேட்கிறது.",
            "\"ஒரு நிமிடம் இரு,\" என்று கவிதா சிரித்தபடி சொன்னாள்.",
            "ரயில் எண் 1263 இன்று காலை 08:30 மணிக்கு 4-வது நடைமேடையிலிருந்து புறப்படும்."
        ),
        "mar" to listOf(
            "नमस्कार! हा आवाज जास्त वेगानेही स्पष्ट, नैसर्गिक आणि ऐकायला सुटसुटीत वाटतो.",
            "\"जरा थांब ना,\" सई हसून म्हणाली, \"गाडी आता स्थानकावर येतच असेल.\"",
            "गाडी क्रमांक 1104 आज सकाळी 09:15 वाजता फलाट क्रमांक 3 वरून सुटेल."
        ),
        "zho" to listOf(
            "你好！这个声音吐字清晰自然，即使提高语速也能轻松听懂每一句话。",
            "“等一下，”林涛笑着说，“你看窗外的雨是不是已经停了？”",
            "第308次列车将于上午09:45从4号站台发车，预计全程需要2小时15分。"
        )
    )

    /** Returns the list of test passages for [locale], matching region first then canonical language. */
    fun passagesFor(locale: Locale): List<String> {
        val lang = VoiceEntry.canonicalLang(locale.iso3Language()).lowercase(Locale.ROOT)
        val lang2 = when (locale.language.lowercase(Locale.ROOT)) {
            "in" -> "id"
            "iw" -> "he"
            "no", "nb", "nn" -> "nob"
            "nl", "dut" -> "nld"
            "de", "ger" -> "de"
            "fr", "fre" -> "fr"
            "zh", "cmn", "zho" -> "zho"
            "bn", "ben" -> "ben"
            "ta", "tam" -> "tam"
            "mr", "mar" -> "mar"
            "sv", "swe" -> "swe"
            "tr", "tur" -> "tur"
            "pl", "pol" -> "pol"
            else -> locale.language.lowercase(Locale.ROOT)
        }
        val regionKey = if (locale.country.isNotBlank()) "${locale.language.lowercase(Locale.ROOT)}-${locale.country.lowercase(Locale.ROOT)}" else ""
        if (regionKey.isNotEmpty()) {
            BY_KEY[regionKey]?.let { return it }
        }
        return BY_KEY[lang2] ?: BY_KEY[lang] ?: BY_KEY.getValue("en")
    }

    /** Returns passage [index] (wrapped cleanly) for [locale]. */
    fun sampleFor(locale: Locale, index: Int): String {
        val list = passagesFor(locale)
        val safeIdx = ((index % list.size) + list.size) % list.size
        return list[safeIdx]
    }

    /** True if [text] is blank or equals any built-in sample/passage (safe to auto-replace on language switch). */
    fun isBuiltInSample(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true
        if (BY_KEY.values.any { list -> list.any { it == trimmed } }) return true
        return GenAiVoices.LOCALES.any { SampleTexts.forLocale(it) == trimmed }
    }
}
