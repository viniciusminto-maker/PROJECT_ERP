package com.projecterp.ponto.services.documents;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

/*
 * Uploaded document HTML (typed, an .html file or a .docx through mammoth) cleaned by an ALLOWLIST: only text,
 * formatting, tables, lists, links (http/https/mailto) and images (http/https or data: inline, as mammoth writes them)
 * stay. Scripts, frames, forms, event handlers, javascript:/vbscript: URLs and any unknown tag or attribute are dropped.
 * The document is still shown in a sandbox; this is the first barrier, not the only one.
 */
@Component
public class HtmlSanitizer {
    private static final Safelist ALLOWED = Safelist.relaxed()
            .addTags("hr", "font", "center", "figure", "figcaption", "section", "article", "header", "footer")
            .addAttributes(":all", "style", "class", "align", "title", "dir", "lang")
            .addAttributes("table", "border", "cellpadding", "cellspacing", "bgcolor")
            .addAttributes("td", "bgcolor", "valign", "nowrap")
            .addAttributes("th", "bgcolor", "valign", "nowrap")
            .addAttributes("tr", "bgcolor", "valign")
            .addAttributes("font", "color", "face", "size")
            .addAttributes("a", "target", "name")
            .addProtocols("img", "src", "http", "https", "data")
            .addProtocols("a", "href", "http", "https", "mailto", "#")
            .preserveRelativeLinks(false);

    /** the body content, cleaned ("" for null) */
    public String clean(String html) {
        if (html == null || html.isEmpty()) return "";
        Document dirty = Jsoup.parseBodyFragment(html);
        Document clean = new Cleaner(ALLOWED).clean(dirty);
        clean.outputSettings().prettyPrint(false);
        return clean.body().html();
    }
}
