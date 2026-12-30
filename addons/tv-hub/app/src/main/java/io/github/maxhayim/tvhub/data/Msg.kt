package io.github.maxhayim.tvhub.data

import android.content.Context
import io.github.maxhayim.tvhub.R

/**
 * The errors the plain classes throw, which the owner reads on screen. English until [load] puts in the TV's
 * language, so the JVM tests run without Android resources.
 */
object Msg {
    var err_redirect_nowhere = "The server redirected without saying where"
        private set
    var err_redirect_unsupported = "The server redirected to an unsupported address"
        private set
    var err_refused = "The server refused access (HTTP %1\$d). Check the address, or the server's allowed networks"
        private set
    var err_not_found = "Nothing at that address (HTTP 404)"
        private set
    var err_http = "The server answered HTTP %1\$d"
        private set
    var err_redirects = "Too many redirects"
        private set
    var err_unknown_host = "Can't find that server. Check the address and the TV's network"
        private set
    var err_timeout = "The server took too long to answer"
        private set
    var err_tls = "The secure connection failed (certificate or TLS problem)"
        private set
    var err_connect = "Can't connect to the server. Is it running and reachable from the TV?"
        private set
    var err_too_large = "The file is too large"
        private set
    var err_network = "Network error: %1\$s"
        private set
    var err_unexpected = "Unexpected error: %1\$s"
        private set
    var err_larger_than = "The file is larger than %1\$d MB"
        private set
    var err_start_http = "The address must start with http:// or https://"
        private set
    var err_not_m3u = "That address did not return an M3U playlist"
        private set
    var err_lineup = "The tuner's channel list could not be read"
        private set
    var err_enter_tuner = "Enter the tuner's address, or scan for it"
        private set

    fun load(c: Context) {
        err_redirect_nowhere = c.getString(R.string.err_redirect_nowhere)
        err_redirect_unsupported = c.getString(R.string.err_redirect_unsupported)
        err_refused = c.getString(R.string.err_refused)
        err_not_found = c.getString(R.string.err_not_found)
        err_http = c.getString(R.string.err_http)
        err_redirects = c.getString(R.string.err_redirects)
        err_unknown_host = c.getString(R.string.err_unknown_host)
        err_timeout = c.getString(R.string.err_timeout)
        err_tls = c.getString(R.string.err_tls)
        err_connect = c.getString(R.string.err_connect)
        err_too_large = c.getString(R.string.err_too_large)
        err_network = c.getString(R.string.err_network)
        err_unexpected = c.getString(R.string.err_unexpected)
        err_larger_than = c.getString(R.string.err_larger_than)
        err_start_http = c.getString(R.string.err_start_http)
        err_not_m3u = c.getString(R.string.err_not_m3u)
        err_lineup = c.getString(R.string.err_lineup)
        err_enter_tuner = c.getString(R.string.err_enter_tuner)
    }
}
