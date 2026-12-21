package com.altomedia.magicnotes.util

data class NaskahStyle(
    val key: String,
    val label: String,
    val description: String,
    val cinematography: List<String>
)

object NaskahStyles {
    val all: List<NaskahStyle> = listOf(
        NaskahStyle(
            key = "21. LIVE ACTION",
            label = "21. LIVE ACTION (Aktor Manusia & Lokasi Nyata)",
            description = "Gaya film menggunakan manusia, lokasi, properti, dan objek nyata yang direkam kamera seperti film bioskop yang diperankan aktor sungguhan.",
            cinematography = listOf(
                "Natural Feature Film Lighting — 35mm Anamorphic Lens, Warm Skin Tones, Shallow Depth of Field",
                "Indonesian Drama Cinema Look — Pencahayaan Alami Tropis, Tekstur Nyata, Kamera Stabil",
                "Golden Hour Outdoor Realism — Cahaya Matahari Sore Lembut, Bayangan Alami, Warna Autentik",
                "Indoor Practical Lighting — Lampu Ruangan Hangat, Kontras Lembut, Fokus Tajam pada Ekspresi Aktor",
            )
        ),
        NaskahStyle(
            key = "22. LIVE ACTION SEMI-REALISTIC",
            label = "22. LIVE ACTION SEMI-REALISTIC (Realistis Sentuhan Artistik)",
            description = "Visual bergaya live action dengan tampilan realistis, namun memiliki sentuhan artistik halus pada pencahayaan, kulit, dan atmosfer warna.",
            cinematography = listOf(
                "Artistic Soft-Glow Live Action — Pencahayaan Halus, Palet Warna Sinematik Pastel-Hangat",
                "K-Drama / J-Drama Aesthetic — Cahaya Wajah Bersih, Bokeh Lembut, Komposisi Simetris",
            )
        ),
        NaskahStyle(
            key = "23. LIVE ACTION ULTRA-REALISTIC",
            label = "23. LIVE ACTION ULTRA-REALISTIC (Kamera Profesional Nyata)",
            description = "Tingkat realisme sangat tinggi: tekstur kulit, rambut, pakaian, bayangan, dan pencahayaan menyerupai rekaman kamera film profesional 8K.",
            cinematography = listOf(
                "ARRI Alexa 65 Raw Cinema — Detail Pori Kulit & Serat Kain Tajam, Pencahayaan Fisik Akurat",
                "IMAX Natural Daylight — Rentang Dinamis Luas, Tanpa Efek Buatan, Warna Akurat Kamera Nyata",
            )
        ),
        NaskahStyle(
            key = "24. LIVE ACTION CINEMATIC",
            label = "24. LIVE ACTION CINEMATIC (Color Grading Film Bioskop)",
            description = "Film live action dengan komposisi kamera profesional, cinematic lighting, depth of field, dan color grading film layar lebar.",
            cinematography = listOf(
                "Teal & Amber Blockbuster Grade — Rim Light Dramatis, Bokeh Sinematik, Pergerakan Kamera Halus",
                "Moody Atmospheric Cinema — Cahaya Jendela Terarah, Kontras Kaya, Framing Layar Lebar",
            )
        ),
        NaskahStyle(
            key = "25. LIVE ACTION DOCUMENTARY",
            label = "25. LIVE ACTION DOCUMENTARY (Dokumenter Kehidupan Nyata)",
            description = "Visual seperti film dokumenter atau rekaman kehidupan nyata dengan pencahayaan alami, lingkungan autentik, dan kamera realistis.",
            cinematography = listOf(
                "Handheld Naturalistic Documentary — Pencahayaan Apa Adanya, Lingkungan Autentik, Fokus Observasional",
                "Portrait Interview & Observational — Cahaya Jendela Alami, Komposisi Jujur dan Realistis",
            )
        ),
        NaskahStyle(
            key = "26. PHOTOREALISTIC CINEMA",
            label = "26. PHOTOREALISTIC CINEMA (Fotografi Nyata Tajam)",
            description = "Menyerupai fotografi film nyata dengan detail lingkungan sangat tajam, pencahayaan natural, dan komposisi sinematik.",
            cinematography = listOf(
                "50mm Prime Photorealistic — Ketajaman Tinggi di Seluruh Bingkai, Pencahayaan Alami Seimbang",
                "Architectural & Environmental Cinema — Garis Perspektif Lurus, Detail Bangunan & Properti Presisi",
            )
        ),
        NaskahStyle(
            key = "27. VINTAGE FILM LOOK",
            label = "27. VINTAGE FILM LOOK (Film Klasik Analog & Grain)",
            description = "Gaya film klasik dengan grain halus, warna analog Kodak/Fuji, kontras khas film lama, dan tekstur nostalgia.",
            cinematography = listOf(
                "Kodak Vision3 500T Analog — Film Grain Halus, Warna Hangat Nostalgia, Highlight Lembut",
                "90s Classic Cinema Aesthetic — Nuansa Retro Hangat, Pencahayaan Tungsten Klasik",
            )
        ),
        NaskahStyle(
            key = "28. DARK CINEMATIC REALISM",
            label = "28. DARK CINEMATIC REALISM (Dramatis & Kontras Kuat)",
            description = "Visual realistis dengan pencahayaan redup dramatis, bayangan kuat, atmosfer misterius, dan warna sinematik mendalam.",
            cinematography = listOf(
                "Low-Key Chiaroscuro Lighting — Bayangan Dalam, Cahaya Tunggal Terarah, Atmosfer Misterius",
                "Nocturnal Rain & Streetlight — Pantulan Cahaya Malam, Kontras Dingin-Hangat Dramatis",
            )
        ),
        NaskahStyle(
            key = "29. HIGH-END HOLLYWOOD CGI",
            label = "29. HIGH-END HOLLYWOOD CGI (Film Blockbuster Megah)",
            description = "Visual CGI berkualitas tinggi seperti film blockbuster modern dengan lingkungan megah, efek atmosfer kompleks, dan rendering sinematik.",
            cinematography = listOf(
                "Epic IMAX Blockbuster VFX — Skala Lingkungan Megah, Volumetric Light, Detail Tinggi",
                "Sci-Fi / Adventure CGI Cinema — Pencahayaan Spektakuler, Komposisi Dinamis",
            )
        ),
        NaskahStyle(
            key = "30. PHOTOREALISTIC SEMI-ANIMATION",
            label = "30. PHOTOREALISTIC SEMI-ANIMATION (Karakter Animasi + Dunia Nyata)",
            description = "Gabungan karakter bergaya animasi ekspresif dengan lingkungan bertekstur realistis yang unik dan artistik.",
            cinematography = listOf(
                "Hybrid Realistic Environment + Stylized Cast — Cahaya Dunia Nyata Menyatu dengan Karakter Artistik",
                "Miniature Depth-of-Field Realism — Pencahayaan Nyata Tajam dengan Karakter Ekspresif",
            )
        ),
        NaskahStyle(
            key = "1. DISNEY 3D ANIMATION",
            label = "1. DISNEY 3D ANIMATION",
            description = "Gaya animasi 3D dengan karakter ekspresif, wajah lembut, warna menarik, visual fantasi, dan pencahayaan sinematik.",
            cinematography = listOf(
                "Magical Rim Lighting & Subsurface Skin — Cahaya Hangat Dongeng, Warna Cerah Kaya",
                "Musical Sweeping Camera — Pencahayaan Lembut Ekspresif, Latar Detail Penuh Warna",
            )
        ),
        NaskahStyle(
            key = "2. PIXAR 3D ANIMATION",
            label = "2. PIXAR 3D ANIMATION",
            description = "Animasi 3D dengan karakter unik, ekspresi emosional kuat, detail tekstur lingkungan tinggi, dan pencahayaan sinematik.",
            cinematography = listOf(
                "Physically-Based Warm Cinema Light — Tekstur Kain & Kayu Detail, Bokeh Lensa Virtual 35mm",
                "Emotional Storytelling Framing — Pencahayaan Jendela Realistis, Fokus Ekspresi Mata",
            )
        ),
        NaskahStyle(
            key = "3. DREAMWORKS 3D ANIMATION",
            label = "3. DREAMWORKS 3D ANIMATION",
            description = "Animasi 3D dengan karakter dinamis, ekspresi wajah ekspresif penuh humor, dan komposisi energik.",
            cinematography = listOf(
                "Dynamic High-Contrast 3D Lighting — Sudut Kamera Lebar Energik, Warna Kontras Hidup",
                "Adventure Comedy 3D Look — Pencahayaan Cerah Dinamis, Detail Tekstur Kaya",
            )
        ),
        NaskahStyle(
            key = "4. STYLIZED 3D CARTOON",
            label = "4. STYLIZED 3D CARTOON",
            description = "Animasi 3D kartun dengan proporsi karakter artistik, bentuk sederhana bersih, warna modern, dan pencahayaan lembut.",
            cinematography = listOf(
                "Modern Stylized Global Illumination — Warna Pastel-Vibrant Bersih, Bayangan Lembut",
                "Clean Shape & Appeal Lighting — Kontras Jelas antara Karakter dan Latar",
            )
        ),
        NaskahStyle(
            key = "5. SEMI-REALISTIC 3D ANIMATION",
            label = "5. SEMI-REALISTIC 3D ANIMATION",
            description = "Animasi 3D dengan proporsi manusia dan lingkungan lebih realistis namun tetap memiliki sentuhan artistik.",
            cinematography = listOf(
                "Balanced Semi-Real 3D Cinema — Proporsi Anatomi Natural, Pencahayaan Film Dramatis",
                "Detailed Environmental 3D — Tekstur Lingkungan Realistis dengan Karakter Halus",
            )
        ),
        NaskahStyle(
            key = "6. HYPER-REALISTIC CGI",
            label = "6. HYPER-REALISTIC CGI",
            description = "Grafik CGI dengan detail sangat tinggi pada tekstur kulit, rambut, pakaian, lingkungan, dan pencahayaan mendekati dunia nyata.",
            cinematography = listOf(
                "Ray-Traced Photoreal CGI — Simulasi Cahaya Akurat, Detail Mikro pada Pakaian & Bangunan",
                "Ultra-Detailed Digital Cinema — Pencahayaan Fisik Realistis Tanpa Noise",
            )
        ),
        NaskahStyle(
            key = "7. JAPANESE ANIME 2D",
            label = "7. JAPANESE ANIME 2D",
            description = "Animasi Jepang 2D dengan desain karakter khas anime, ekspresi emosional, background lukisan artistik, dan komposisi sinematik.",
            cinematography = listOf(
                "Makoto Shinkai Sky & Light — Pantulan Cahaya Matahari, Awan Detail, Warna Emosional",
                "Classic Studio Cel-Shaded 2D — Garis Bersih, Bayangan Tegas, Latar Lukisan Tangan",
            )
        ),
        NaskahStyle(
            key = "8. CLASSIC 2D CARTOON",
            label = "8. CLASSIC 2D CARTOON",
            description = "Kartun 2D tradisional dengan garis tegas, bentuk karakter sederhana, gerakan fleksibel, dan ekspresi komedi.",
            cinematography = listOf(
                "Hand-Drawn Cel Cartoon — Garis Tinta Tegas, Warna Solid Cerah, Latar Ilustrasi Klasik",
                "Saturday Morning 2D Look — Pencahayaan Cerah Merata, Komposisi Jelas dan Mudah Dibaca",
            )
        ),
        NaskahStyle(
            key = "9. CHIBI ANIMATION",
            label = "9. CHIBI ANIMATION",
            description = "Karakter berukuran mungil dengan kepala besar, tubuh kecil, ekspresi lucu, dan visual imut penuh warna.",
            cinematography = listOf(
                "Cute Pastel Chibi Stage — Cahaya Lembut Cerah, Warna Hangat Menggemaskan",
                "Playful Toy-Scale Framing — Fokus Dekat Ekspresi Lucu, Latar Sederhana Bersih",
            )
        ),
        NaskahStyle(
            key = "10. STOP MOTION CLAY",
            label = "10. STOP MOTION CLAY",
            description = "Gaya animasi seperti karakter dari plastisin atau tanah liat dengan tekstur handmade dan pencahayaan studio miniatur.",
            cinematography = listOf(
                "Aardman / Laika Miniature Studio — Tekstur Sidik Jari Tanah Liat Halus, Depth of Field Makro",
                "Warm Tabletop Diorama Light — Lampu Studio Miniatur Hangat, Tekstur Kain & Kayu Nyata",
            )
        ),
        NaskahStyle(
            key = "11. LEGO / TOY ANIMATION",
            label = "11. LEGO / TOY ANIMATION",
            description = "Visual seperti mainan balok atau figur miniatur dengan lingkungan buatan dari balok dan pantulan plastik realistis.",
            cinematography = listOf(
                "Brickfilm Macro Studio — Kilau Plastik ABS Realistis, Miniatur Kota Balok Detail",
                "Bright Toybox Cinema — Pencahayaan Studio Cerah, Efek Debu & Cahaya Miniatur",
            )
        ),
        NaskahStyle(
            key = "12. LOW-POLY 3D",
            label = "12. LOW-POLY 3D",
            description = "Grafik 3D dengan bentuk geometris sederhana, detail minimalis, dan tampilan sisi polygon yang terlihat jelas.",
            cinematography = listOf(
                "Faceted Geometric Sunlight — Bayangan Tajam di Setiap Sisi Polygon, Palet Warna Harmonis",
                "Minimalist Indie 3D Look — Pencahayaan Gradien Lembut, Bentuk Bersih",
            )
        ),
        NaskahStyle(
            key = "13. VOXEL ANIMATION",
            label = "13. VOXEL ANIMATION",
            description = "Visual yang tersusun dari kubus-kubus kecil tiga dimensi yang rapi dengan pencahayaan modern.",
            cinematography = listOf(
                "Isometric Voxel Ray-Tracing — Cahaya Matahari Menembus Kubus, Bayangan Lembut Rapi",
                "Block-World Adventure Lighting — Warna Cerah Tegas, Langit & Lingkungan Kubik Konsisten",
            )
        ),
        NaskahStyle(
            key = "14. PAPER CUT-OUT ANIMATION",
            label = "14. PAPER CUT-OUT ANIMATION",
            description = "Gaya animasi seperti potongan kertas berlapis dengan karakter dan latar berbentuk ilustrasi bertekstur serat kertas.",
            cinematography = listOf(
                "Layered Diorama Shadowbox — Bayangan Halus Antar Lapisan Kertas, Tekstur Karton Artistik",
                "Storybook Pop-Up Lighting — Pencahayaan Hangat dari Samping Menonjolkan Kedalaman Kertas",
            )
        ),
        NaskahStyle(
            key = "15. MOTION COMIC",
            label = "15. MOTION COMIC",
            description = "Visual seperti ilustrasi komik digital dengan tinta tegas, arsiran dramatis, dan pencahayaan panel sinematik.",
            cinematography = listOf(
                "Graphic Novel Ink & Halftone — Garis Tinta Tegas, Warna Kontras Dramatis",
                "Modern Webtoon Cinematic — Pencahayaan Neon/Senja Halus dengan Garis Ilustrasi Bersih",
            )
        ),
        NaskahStyle(
            key = "16. WATERCOLOR ANIMATION",
            label = "16. WATERCOLOR ANIMATION",
            description = "Gaya visual seperti lukisan cat air dengan tekstur kertas lembut, perpaduan warna artistik, dan suasana puitis.",
            cinematography = listOf(
                "Hand-Painted Gouache & Watercolor — Sapuan Kuas Lembut, Tekstur Kertas Cat Air Alami",
                "Dreamy Pastel Wash — Transisi Warna Hangat Puitis, Cahaya Difus Lembut",
            )
        ),
        NaskahStyle(
            key = "17. 2D–3D HYBRID ANIMATION",
            label = "17. 2D–3D HYBRID ANIMATION",
            description = "Menggabungkan karakter 3D dengan elemen garis 2D, arsiran ilustrasi, dan gaya visual modern.",
            cinematography = listOf(
                "Spider-Verse Stylized Hybrid — Garis Tinta 2D di Atas Model 3D, Warna Berani & Dinamis",
                "Arcane Painterly 3D — Tekstur Lukisan Tangan di Setiap Permukaan 3D, Cahaya Dramatis",
            )
        ),
        NaskahStyle(
            key = "18. RETRO 3D ANIMATION",
            label = "18. RETRO 3D ANIMATION",
            description = "Gaya CGI klasik era akhir 90-an/awal 2000-an dengan tekstur nostalgia dan pencahayaan retro khas animasi komputer awal.",
            cinematography = listOf(
                "Early 2000s Classic CGI — Tekstur Permukaan Halus Nostalgia, Pencahayaan Studio Klasik",
                "90s Computer Animation Aesthetic — Warna Cerah Retro, Komposisi Jelas dan Rapi",
            )
        ),
        NaskahStyle(
            key = "19. FANTASY 3D ANIMATION",
            label = "19. FANTASY 3D ANIMATION",
            description = "Animasi 3D dengan dunia fantasi, arsitektur megah, cahaya magis lembut, dan suasana petualangan.",
            cinematography = listOf(
                "Ethereal Fantasy Volumetric Light — Partikel Cahaya Halus, Lingkungan Megah Penuh Detail",
                "Enchanted Realm Cinema — Warna Kaya, Pencahayaan Senja & Malam Bercahaya",
            )
        ),
        NaskahStyle(
            key = "20. CINEMATIC GAME ANIMATION",
            label = "20. CINEMATIC GAME ANIMATION",
            description = "Gaya visual seperti cutscene game modern generasi terbaru dengan karakter 3D detail, kamera sinematik, dan pencahayaan realistis.",
            cinematography = listOf(
                "Unreal Engine 5 Cutscene Look — Global Illumination Realistis, Detail Kostum & Latar Tinggi",
                "Next-Gen Story Driven Camera — Depth of Field Sinematik, Pencahayaan Dramatis Terarah",
            )
        ),
        NaskahStyle(
            key = "31. STICKMAN ANIMATION",
            label = "31. STICKMAN ANIMATION (Karakter Stickman Ekspresif)",
            description = "Animasi karakter stickman ekspresif dengan garis bersih, bahasa tubuh kuat, dan latar belakang lingkungan konsisten yang jelas.",
            cinematography = listOf(
                "Clean White/Paper Sketch World — Garis Hitam Tegas, Aksen Warna Karakter Konsisten",
                "Modern Colored Stickman Cinema — Latar Belakang Ilustrasi Lengkap dengan Karakter Stickman Ekspresif",
            )
        ),
    )

    val default: NaskahStyle = all.first { it.key == "21. LIVE ACTION" }

    fun byKey(key: String): NaskahStyle = all.firstOrNull { it.key == key } ?: default
}
