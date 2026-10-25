package com.servicehub.util;

import org.apache.commons.text.translate.CharSequenceTranslator;
import org.apache.commons.text.translate.EntityArrays;
import org.apache.commons.text.translate.LookupTranslator;

/**
 * Higieniza texto livre antes de gravar: remove caracteres de controle e escapa &, <, > e "
 * para que um "<script>" enviado num título ou bio não seja interpretado por um front-end.
 * Não usa StringEscapeUtils.escapeHtml4 porque ele também converte acentos ("ç" vira "&ccedil;").
 */
public final class TextSanitizer {

    private static final CharSequenceTranslator HTML_SPECIAL_CHARS = new LookupTranslator(EntityArrays.BASIC_ESCAPE);

    private TextSanitizer() {
    }

    public static String clean(String text) {
        if (text == null) {
            return null;
        }
        String withoutControlChars = text.replaceAll("[\\p{Cntrl}&&[^\\r\\n\\t]]", "");
        return HTML_SPECIAL_CHARS.translate(withoutControlChars.trim());
    }
}
