package com.example.mts_lec_project

// Sample data shared by the Produksi list and the Detail page.
// Replace with a real database / API later. The order of `list` matches the cards in activity_produksi.xml.
data class Pesanan(
    val code: String,
    val name: String,
    val customer: String,
    val qty: Int,
    val value: String,
    val deadline: String,
    val urgent: Boolean,
    val material: String,
    var stage: Int,                 // 0 = Pending, 1 = Persiapan, 2 = Pengerjaan, 3 = Selesai
    val times: MutableList<String>  // time each stage was reached (index = stage)
)

object PesananData {
    val stages = listOf("Pending", "Persiapan", "Pengerjaan", "Selesai")

    val list = mutableListOf(
        Pesanan(
            "#PR-0241", "Seragam Sekolah", "Sdri Jaya", 50, "Rp 12.500.000",
            "Besok \u00b7 12 Jun", true, "Katun 24s \u00b7 42 m", 2,
            mutableListOf("8 Jun, 09.15", "9 Jun, 08.00", "10 Jun, 07.30", "")
        ),
        Pesanan(
            "#PR-0239", "Kaos Polos Tomat", "Toko Berkah", 200, "Rp 5.600.000",
            "18 Jun", false, "Katun 24s \u00b7 160 m", 1,
            mutableListOf("9 Jun, 10.00", "10 Jun, 13.30", "", "")
        ),
        Pesanan(
            "#PR-0243", "Merchandise Raya", "PT Mitra Raya", 80, "Rp 4.800.000",
            "25 Jun", false, "Polyester \u00b7 64 m", 0,
            mutableListOf("11 Jun, 09.00", "", "", "")
        ),
        Pesanan(
            "#PR-0236", "License Banner Cafe", "Cafe Luna", 30, "Rp 1.950.000",
            "Selesai 9 Jun", false, "Polyester \u00b7 24 m", 3,
            mutableListOf("2 Jun, 09.00", "3 Jun, 11.00", "5 Jun, 08.00", "9 Jun, 16.30")
        )
    )
}
