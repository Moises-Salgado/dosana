package com.dosana.app.domain

import com.dosana.app.data.db.MedForm
import java.text.Normalizer
import java.util.Locale

/**
 * Medicamento frecuente para autocompletar el editor: nombre genérico en cada idioma,
 * presentación habitual y concentraciones comunes (con punto decimal; se muestran según el idioma).
 * Es una ayuda para escribir menos, no una base de datos clínica.
 */
data class CommonMed(val es: String, val en: String, val pt: String, val form: MedForm, val strengths: List<String>) {
    fun name(lang: Lang = Lang.current()): String =
        when (lang) {
            Lang.ES -> es
            Lang.EN -> en
            Lang.PT -> pt
        }

    fun strengthLabels(lang: Lang = Lang.current()): List<String> = strengths.map { if (lang == Lang.EN) it else it.replace('.', ',') }
}

object CommonMeds {
    private val T = MedForm.TABLET
    private val C = MedForm.CAPSULE

    val all: List<CommonMed> =
        listOf(
            CommonMed("Paracetamol", "Acetaminophen (paracetamol)", "Paracetamol", T, listOf("500 mg", "1 g")),
            CommonMed("Ibuprofeno", "Ibuprofen", "Ibuprofeno", T, listOf("400 mg", "600 mg")),
            CommonMed("Ácido acetilsalicílico", "Aspirin", "Ácido acetilsalicílico", T, listOf("100 mg", "500 mg")),
            CommonMed("Naproxeno", "Naproxen", "Naproxeno", T, listOf("275 mg", "550 mg")),
            CommonMed("Tramadol", "Tramadol", "Tramadol", C, listOf("50 mg")),
            CommonMed("Omeprazol", "Omeprazole", "Omeprazol", C, listOf("20 mg", "40 mg")),
            CommonMed("Pantoprazol", "Pantoprazole", "Pantoprazol", T, listOf("20 mg", "40 mg")),
            CommonMed("Domperidona", "Domperidone", "Domperidona", T, listOf("10 mg")),
            CommonMed("Metoclopramida", "Metoclopramide", "Metoclopramida", T, listOf("10 mg")),
            CommonMed("Losartán", "Losartan", "Losartana", T, listOf("50 mg", "100 mg")),
            CommonMed("Enalapril", "Enalapril", "Enalapril", T, listOf("5 mg", "10 mg", "20 mg")),
            CommonMed("Amlodipino", "Amlodipine", "Anlodipino", T, listOf("5 mg", "10 mg")),
            CommonMed("Hidroclorotiazida", "Hydrochlorothiazide", "Hidroclorotiazida", T, listOf("25 mg", "50 mg")),
            CommonMed("Furosemida", "Furosemide", "Furosemida", T, listOf("40 mg")),
            CommonMed("Bisoprolol", "Bisoprolol", "Bisoprolol", T, listOf("2.5 mg", "5 mg")),
            CommonMed("Carvedilol", "Carvedilol", "Carvedilol", T, listOf("6.25 mg", "12.5 mg", "25 mg")),
            CommonMed("Atorvastatina", "Atorvastatin", "Atorvastatina", T, listOf("10 mg", "20 mg", "40 mg")),
            CommonMed("Rosuvastatina", "Rosuvastatin", "Rosuvastatina", T, listOf("10 mg", "20 mg")),
            CommonMed("Simvastatina", "Simvastatin", "Sinvastatina", T, listOf("20 mg", "40 mg")),
            CommonMed("Clopidogrel", "Clopidogrel", "Clopidogrel", T, listOf("75 mg")),
            CommonMed("Warfarina", "Warfarin", "Varfarina", T, listOf("5 mg")),
            CommonMed("Apixabán", "Apixaban", "Apixabana", T, listOf("2.5 mg", "5 mg")),
            CommonMed("Metformina", "Metformin", "Metformina", T, listOf("500 mg", "850 mg", "1000 mg")),
            CommonMed("Insulina glargina", "Insulin glargine", "Insulina glargina", MedForm.INJECTION, listOf("100 UI/ml")),
            CommonMed("Levotiroxina", "Levothyroxine", "Levotiroxina", T, listOf("25 mcg", "50 mcg", "75 mcg", "100 mcg")),
            CommonMed("Sertralina", "Sertraline", "Sertralina", T, listOf("50 mg", "100 mg")),
            CommonMed("Escitalopram", "Escitalopram", "Escitalopram", T, listOf("10 mg", "20 mg")),
            CommonMed("Fluoxetina", "Fluoxetine", "Fluoxetina", C, listOf("20 mg")),
            CommonMed("Paroxetina", "Paroxetine", "Paroxetina", T, listOf("20 mg")),
            CommonMed("Venlafaxina", "Venlafaxine", "Venlafaxina", C, listOf("75 mg", "150 mg")),
            CommonMed("Pregabalina", "Pregabalin", "Pregabalina", C, listOf("75 mg", "150 mg")),
            CommonMed("Gabapentina", "Gabapentin", "Gabapentina", C, listOf("300 mg", "400 mg")),
            CommonMed("Quetiapina", "Quetiapine", "Quetiapina", T, listOf("25 mg", "100 mg")),
            CommonMed("Clonazepam", "Clonazepam", "Clonazepam", T, listOf("0.5 mg", "2 mg")),
            CommonMed("Alprazolam", "Alprazolam", "Alprazolam", T, listOf("0.25 mg", "0.5 mg")),
            CommonMed("Zolpidem", "Zolpidem", "Zolpidem", T, listOf("10 mg")),
            CommonMed("Melatonina", "Melatonin", "Melatonina", T, listOf("3 mg")),
            CommonMed("Loratadina", "Loratadine", "Loratadina", T, listOf("10 mg")),
            CommonMed("Cetirizina", "Cetirizine", "Cetirizina", T, listOf("10 mg")),
            CommonMed("Salbutamol", "Albuterol (salbutamol)", "Salbutamol", MedForm.INHALER, listOf("100 mcg")),
            CommonMed("Budesonida", "Budesonide", "Budesonida", MedForm.INHALER, listOf("200 mcg")),
            CommonMed("Prednisona", "Prednisone", "Prednisona", T, listOf("5 mg", "20 mg")),
            CommonMed("Amoxicilina", "Amoxicillin", "Amoxicilina", C, listOf("500 mg", "875 mg")),
            CommonMed("Azitromicina", "Azithromycin", "Azitromicina", T, listOf("500 mg")),
            CommonMed("Ciprofloxacino", "Ciprofloxacin", "Ciprofloxacino", T, listOf("500 mg")),
            CommonMed("Alopurinol", "Allopurinol", "Alopurinol", T, listOf("100 mg", "300 mg")),
            CommonMed("Tamsulosina", "Tamsulosin", "Tansulosina", C, listOf("0.4 mg")),
            CommonMed("Ácido fólico", "Folic acid", "Ácido fólico", T, listOf("1 mg", "5 mg")),
            CommonMed("Vitamina D", "Vitamin D", "Vitamina D", C, listOf("1000 UI", "50000 UI")),
            CommonMed("Sulfato ferroso", "Ferrous sulfate", "Sulfato ferroso", T, listOf("200 mg")),
        )

    /**
     * Sugerencias para lo escrito: busca en los tres idiomas sin importar tildes ni mayúsculas;
     * primero los que empiezan con el texto. Nada si hay menos de 2 letras o ya coincide exacto.
     */
    fun search(query: String, lang: Lang = Lang.current(), limit: Int = 5): List<CommonMed> {
        val q = normalize(query)
        if (q.length < 2) return emptyList()
        if (all.any { normalize(it.name(lang)) == q }) return emptyList()
        val matches = all.filter { med -> listOf(med.es, med.en, med.pt).any { normalize(it).contains(q) } }
        return matches.sortedBy { med -> if (listOf(med.es, med.en, med.pt).any { normalize(it).startsWith(q) }) 0 else 1 }.take(limit)
    }

    /** El medicamento frecuente con ese nombre exacto (en cualquier idioma), para ofrecer sus concentraciones. */
    fun find(name: String): CommonMed? {
        val q = normalize(name)
        return all.firstOrNull { med -> listOf(med.es, med.en, med.pt).any { normalize(it) == q } }
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
}
