/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.7.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.barcode

import com.google.zxing.BarcodeFormat

/**
 * Les onze symbologies acceptées par Fidélo.
 *
 * Le nom de la constante (EAN_13, QR_CODE…) est ce qui est enregistré en base
 * et dans les sauvegardes : il ne doit jamais changer.
 *
 * @property libelle nom affiché à l'utilisateur
 * @property zxing format correspondant dans ZXing
 * @property numerique vrai si le format n'accepte que des chiffres
 * @property carre vrai pour les codes 2D carrés (QR, Data Matrix, Aztec)
 * @property aide rappel de ce que le format accepte
 */
enum class FormatCode(
    val libelle: String,
    val zxing: BarcodeFormat,
    val numerique: Boolean,
    val carre: Boolean,
    val aide: String,
) {
    EAN_13("EAN-13", BarcodeFormat.EAN_13, true, false, "12 ou 13 chiffres (le 13e est la clé de contrôle)"),
    EAN_8("EAN-8", BarcodeFormat.EAN_8, true, false, "7 ou 8 chiffres (le 8e est la clé de contrôle)"),
    UPC_A("UPC-A", BarcodeFormat.UPC_A, true, false, "11 ou 12 chiffres (le 12e est la clé de contrôle)"),
    UPC_E("UPC-E", BarcodeFormat.UPC_E, true, false, "7 ou 8 chiffres, commençant par 0 ou 1"),
    CODE_128("Code 128", BarcodeFormat.CODE_128, false, false, "lettres, chiffres et symboles courants, sans accents"),
    CODE_39("Code 39", BarcodeFormat.CODE_39, false, false, "lettres sans accents, chiffres et - . $ / + % espace"),
    ITF("ITF", BarcodeFormat.ITF, true, false, "un nombre pair de chiffres"),
    QR_CODE("QR Code", BarcodeFormat.QR_CODE, false, true, "texte quelconque"),
    DATA_MATRIX("Data Matrix", BarcodeFormat.DATA_MATRIX, false, true, "texte quelconque"),
    PDF_417("PDF417", BarcodeFormat.PDF_417, false, false, "texte quelconque"),
    AZTEC("Aztec", BarcodeFormat.AZTEC, false, true, "texte quelconque"),
    ;

    companion object {
        /** Retrouve un format à partir de son nom enregistré, ou null s'il est inconnu. */
        fun depuisNom(nom: String): FormatCode? = entries.firstOrNull { it.name == nom }

        /** Retrouve un format à partir de son équivalent ZXing, ou null s'il n'est pas accepté. */
        fun depuisZxing(format: BarcodeFormat): FormatCode? = entries.firstOrNull { it.zxing == format }

        /**
         * Devine le format le plus probable d'un numéro tapé à la main, ou null
         * si rien n'est encore saisi. Règles, par ordre :
         * - 13 chiffres : EAN-13 (une clé fausse sera signalée, c'est souvent une faute de frappe) ;
         * - 12 chiffres dont la clé est juste : UPC-A (rangé ensuite en EAN-13 précédé d'un 0) ;
         * - 8 chiffres dont la clé est juste : EAN-8 ;
         * - tout autre numéro, ou texte court sans accents : Code 128, le plus courant
         *   sur les cartes de fidélité ;
         * - texte long ou accentué : QR Code.
         */
        fun deviner(saisie: String): FormatCode? {
            val texte = saisie.trim()
            if (texte.isEmpty()) return null
            val chiffres = texte.filterNot { it.isWhitespace() }
            if (chiffres.all { it in '0'..'9' }) {
                return when {
                    chiffres.length == 13 -> EAN_13
                    chiffres.length == 12 && cleValide(chiffres) -> UPC_A
                    chiffres.length == 8 && cleValide(chiffres) -> EAN_8
                    else -> CODE_128
                }
            }
            return if (texte.length <= 48 && texte.all { it.code in 32..126 }) CODE_128 else QR_CODE
        }

        /** Vrai si le dernier chiffre est la clé de contrôle EAN / UPC des précédents. */
        fun cleValide(chiffres: String): Boolean {
            val somme = chiffres.dropLast(1).reversed()
                .mapIndexed { i, c -> (c - '0') * (if (i % 2 == 0) 3 else 1) }.sum()
            return (10 - somme % 10) % 10 == chiffres.last() - '0'
        }

        /**
         * Forme sous laquelle un code est rangé. Un UPC-A est un EAN-13 commençant
         * par 0, aux barres identiques : en Europe il est imprimé sur 13 chiffres,
         * on le range donc ainsi.
         */
        fun canonique(valeur: String, format: FormatCode): Pair<String, FormatCode> =
            if (format == UPC_A && valeur.length == 12) "0$valeur" to EAN_13 else valeur to format
    }
}
