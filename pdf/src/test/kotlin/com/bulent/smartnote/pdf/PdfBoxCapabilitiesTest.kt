package com.bulent.smartnote.pdf

import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import java.io.InputStream
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parçalı yazma planının (docs/PDF-BELLEK-PLAN.md, Adım 1) dayandığı PDFBox API'lerini sabitler:
 * parça PDF'lerini `PDFMergerUtility` ile birleştirmek ve gerektiğinde `MemoryUsageSetting` ile
 * geçici dosyaya taşmak. PDFBox sürümü yükseltilince imza değişirse bu test kırılır.
 *
 * Yalnızca imzalar kontrol edilir; PDF üretilmez, Android çalışma zamanı gerekmez.
 */
class PdfBoxCapabilitiesTest {

    @Test
    fun birlestirmeApiSiBeklenenImzada() {
        val append = PDFMergerUtility::class.java.getMethod(
            "appendDocument",
            PDDocument::class.java,
            PDDocument::class.java,
        )
        assertTrue("appendDocument iki PDDocument almalı", append.parameterCount == 2)

        val merge = PDFMergerUtility::class.java.getMethod(
            "mergeDocuments",
            MemoryUsageSetting::class.java,
        )
        assertTrue("mergeDocuments bellek ayarı almalı", merge.parameterCount == 1)
    }

    @Test
    fun bellekAyariGeciciDosyayaTasabilir() {
        val setting = MemoryUsageSetting.setupTempFileOnly()
        assertTrue("Geçici dosya modu açık olmalı", setting.useTempFile())
        setting.setTempDir(File("."))
        assertTrue("Geçici dizin atanabilmeli", setting.tempDir != null)

        val mixed = MemoryUsageSetting.setupMixed(64L * 1024 * 1024)
        assertTrue("Karma mod ana belleği de kullanmalı", mixed.useMainMemory())
    }

    @Test
    fun belgeDosyadanBellekAyariylaYuklenipDosyayaYazilabilir() {
        PDDocument::class.java.getConstructor(MemoryUsageSetting::class.java)
        PDDocument::class.java.getMethod("load", File::class.java, MemoryUsageSetting::class.java)
        PDDocument::class.java.getMethod("load", InputStream::class.java, MemoryUsageSetting::class.java)
        PDDocument::class.java.getMethod("save", File::class.java)
        PDDocument::class.java.getMethod("save", java.io.OutputStream::class.java)
    }
}
