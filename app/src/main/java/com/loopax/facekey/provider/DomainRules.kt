package com.loopax.facekey.provider

/**
 * Guards against an rpId that is a public suffix ("com", "co.in"), which would let one site
 * claim passkeys for every site under it. Not a full Public Suffix List: covers bare TLDs and
 * common two-level suffixes. TODO: bundle the full PSL if you need complete coverage.
 */
object DomainRules {
    private val MULTI_LEVEL_SUFFIXES = setOf(
        "co.in", "net.in", "org.in", "gov.in", "ac.in", "edu.in", "res.in", "firm.in", "gen.in", "ind.in",
        "co.uk", "org.uk", "ac.uk", "gov.uk", "me.uk", "ltd.uk", "plc.uk",
        "com.au", "net.au", "org.au", "edu.au", "gov.au",
        "co.jp", "ne.jp", "or.jp", "ac.jp", "go.jp",
        "com.br", "com.cn", "com.sg", "com.my", "com.pk", "com.bd", "com.np", "com.lk",
        "co.nz", "co.za", "co.kr", "com.tr", "com.mx", "com.ar", "com.sa", "com.eg",
        "github.io", "vercel.app", "netlify.app", "pages.dev", "web.app", "firebaseapp.com",
        "herokuapp.com", "appspot.com", "blogspot.com", "azurewebsites.net", "cloudfront.net",
    )

    fun isValidRpId(rpId: String): Boolean {
        val id = rpId.lowercase()
        if (id == "localhost") return true
        if (id.isEmpty() || id.startsWith(".") || id.endsWith(".") || ".." in id) return false
        if (!id.contains('.')) return false
        if (id in MULTI_LEVEL_SUFFIXES) return false
        if (id.all { it.isDigit() || it == '.' }) return false // IP addresses aren't valid rpIds
        return id.all { it.isLetterOrDigit() || it == '-' || it == '.' }
    }
}
