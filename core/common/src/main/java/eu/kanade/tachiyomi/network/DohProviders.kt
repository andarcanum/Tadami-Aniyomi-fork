package eu.kanade.tachiyomi.network

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Based on https://github.com/square/okhttp/blob/ef5d0c83f7bbd3a0c0534e7ca23cbc4ee7550f3b/okhttp-dnsoverhttps/src/test/java/okhttp3/dnsoverhttps/DohProviders.java
 */

const val PREF_DOH_CLOUDFLARE = 1
const val PREF_DOH_GOOGLE = 2
const val PREF_DOH_ADGUARD = 3
const val PREF_DOH_QUAD9 = 4
const val PREF_DOH_ALIDNS = 5
const val PREF_DOH_DNSPOD = 6
const val PREF_DOH_360 = 7
const val PREF_DOH_QUAD101 = 8
const val PREF_DOH_MULLVAD = 9
const val PREF_DOH_CONTROLD = 10
const val PREF_DOH_NJALLA = 11
const val PREF_DOH_SHECAN = 12
const val PREF_DOH_LIBREDNS = 13

/**
 * Dedicated lightweight OkHttp client for DoH lookups: no app interceptors, no cover/Cloudflare
 * logic, no shared 64MB disk cache. Keeps DoH bootstrap fast and isolated from app traffic.
 */
private val dohBootstrapClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .fastFallback(true)
        .build()
}

private fun buildSmartDoh(url: String, vararg bootstrapHosts: InetAddress): SmartDns {
    val doh = DnsOverHttps.Builder()
        .client(dohBootstrapClient)
        .url(url.toHttpUrl())
        .bootstrapDnsHosts(*bootstrapHosts)
        .build()
    return SmartDns(primary = doh, fallback = Dns.SYSTEM)
}

private fun dohCloudflareSmartDns(): SmartDns = buildSmartDoh(
    "https://cloudflare-dns.com/dns-query",
    InetAddress.getByName("162.159.36.1"),
    InetAddress.getByName("162.159.46.1"),
    InetAddress.getByName("1.1.1.1"),
    InetAddress.getByName("1.0.0.1"),
    InetAddress.getByName("162.159.132.53"),
    InetAddress.getByName("2606:4700:4700::1111"),
    InetAddress.getByName("2606:4700:4700::1001"),
    InetAddress.getByName("2606:4700:4700::0064"),
    InetAddress.getByName("2606:4700:4700::6400"),
)

private fun dohGoogleSmartDns(): SmartDns = buildSmartDoh(
    "https://dns.google/dns-query",
    InetAddress.getByName("8.8.4.4"),
    InetAddress.getByName("8.8.8.8"),
    InetAddress.getByName("2001:4860:4860::8888"),
    InetAddress.getByName("2001:4860:4860::8844"),
)

// AdGuard "Default" DNS works too but for the sake of making sure no site is blacklisted,
// we use "Unfiltered"
private fun dohAdGuardSmartDns(): SmartDns = buildSmartDoh(
    "https://dns-unfiltered.adguard.com/dns-query",
    InetAddress.getByName("94.140.14.140"),
    InetAddress.getByName("94.140.14.141"),
    InetAddress.getByName("2a10:50c0::1:ff"),
    InetAddress.getByName("2a10:50c0::2:ff"),
)

private fun dohQuad9SmartDns(): SmartDns = buildSmartDoh(
    "https://dns.quad9.net/dns-query",
    InetAddress.getByName("9.9.9.9"),
    InetAddress.getByName("149.112.112.112"),
    InetAddress.getByName("2620:fe::fe"),
    InetAddress.getByName("2620:fe::9"),
)

private fun dohAliDNSSmartDns(): SmartDns = buildSmartDoh(
    "https://dns.alidns.com/dns-query",
    InetAddress.getByName("223.5.5.5"),
    InetAddress.getByName("223.6.6.6"),
    InetAddress.getByName("2400:3200::1"),
    InetAddress.getByName("2400:3200:baba::1"),
)

private fun dohDNSPodSmartDns(): SmartDns = buildSmartDoh(
    "https://doh.pub/dns-query",
    InetAddress.getByName("1.12.12.12"),
    InetAddress.getByName("120.53.53.53"),
)

private fun doh360SmartDns(): SmartDns = buildSmartDoh(
    "https://doh.360.cn/dns-query",
    InetAddress.getByName("101.226.4.6"),
    InetAddress.getByName("218.30.118.6"),
    InetAddress.getByName("123.125.81.6"),
    InetAddress.getByName("140.207.198.6"),
    InetAddress.getByName("180.163.249.75"),
    InetAddress.getByName("101.199.113.208"),
    InetAddress.getByName("36.99.170.86"),
)

private fun dohQuad101SmartDns(): SmartDns = buildSmartDoh(
    "https://dns.twnic.tw/dns-query",
    InetAddress.getByName("101.101.101.101"),
    InetAddress.getByName("2001:de4::101"),
    InetAddress.getByName("2001:de4::102"),
)

/*
 * Mullvad DoH
 * without ad blocking option
 * Source: https://mullvad.net/en/help/dns-over-https-and-dns-over-tls
 */
private fun dohMullvadSmartDns(): SmartDns = buildSmartDoh(
    "https://dns.mullvad.net/dns-query",
    InetAddress.getByName("194.242.2.2"),
    InetAddress.getByName("2a07:e340::2"),
)

/*
 * Control D
 * unfiltered option
 * Source: https://controld.com/free-dns/?
 */
private fun dohControlDSmartDns(): SmartDns = buildSmartDoh(
    "https://freedns.controld.com/p0",
    InetAddress.getByName("76.76.2.0"),
    InetAddress.getByName("76.76.10.0"),
    InetAddress.getByName("2606:1a40::"),
    InetAddress.getByName("2606:1a40:1::"),
)

/*
 * Njalla
 * Non logging and uncensored
 */
private fun dohNajallaSmartDns(): SmartDns = buildSmartDoh(
    "https://dns.njal.la/dns-query",
    InetAddress.getByName("95.215.19.53"),
    InetAddress.getByName("2001:67c:2354:2::53"),
)

/**
 * Source: https://shecan.ir/
 */
private fun dohShecanSmartDns(): SmartDns = buildSmartDoh(
    "https://free.shecan.ir/dns-query",
    InetAddress.getByName("178.22.122.100"),
    InetAddress.getByName("185.51.200.2"),
)

/**
 * Source: https://libredns.gr/
 */
private fun dohLibreDNSSmartDns(): SmartDns = buildSmartDoh(
    "https://doh.libredns.gr/dns-query",
    InetAddress.getByName("116.202.176.26"),
    InetAddress.getByName("2a01:4f8:1c0c:8274::1"),
)

/**
 * Returns the [SmartDns] resolver for the selected DoH provider. With DoH disabled the system
 * resolver is still wrapped in [SmartDns] for in-memory caching.
 */
fun smartDnsForProvider(provider: Int): SmartDns = when (provider) {
    PREF_DOH_CLOUDFLARE -> dohCloudflareSmartDns()
    PREF_DOH_GOOGLE -> dohGoogleSmartDns()
    PREF_DOH_ADGUARD -> dohAdGuardSmartDns()
    PREF_DOH_QUAD9 -> dohQuad9SmartDns()
    PREF_DOH_ALIDNS -> dohAliDNSSmartDns()
    PREF_DOH_DNSPOD -> dohDNSPodSmartDns()
    PREF_DOH_360 -> doh360SmartDns()
    PREF_DOH_QUAD101 -> dohQuad101SmartDns()
    PREF_DOH_MULLVAD -> dohMullvadSmartDns()
    PREF_DOH_CONTROLD -> dohControlDSmartDns()
    PREF_DOH_NJALLA -> dohNajallaSmartDns()
    PREF_DOH_SHECAN -> dohShecanSmartDns()
    PREF_DOH_LIBREDNS -> dohLibreDNSSmartDns()
    else -> SmartDns(primary = Dns.SYSTEM, fallback = null)
}

fun OkHttpClient.Builder.dohCloudflare() = dns(dohCloudflareSmartDns())

fun OkHttpClient.Builder.dohGoogle() = dns(dohGoogleSmartDns())

fun OkHttpClient.Builder.dohAdGuard() = dns(dohAdGuardSmartDns())

fun OkHttpClient.Builder.dohQuad9() = dns(dohQuad9SmartDns())

fun OkHttpClient.Builder.dohAliDNS() = dns(dohAliDNSSmartDns())

fun OkHttpClient.Builder.dohDNSPod() = dns(dohDNSPodSmartDns())

fun OkHttpClient.Builder.doh360() = dns(doh360SmartDns())

fun OkHttpClient.Builder.dohQuad101() = dns(dohQuad101SmartDns())

fun OkHttpClient.Builder.dohMullvad() = dns(dohMullvadSmartDns())

fun OkHttpClient.Builder.dohControlD() = dns(dohControlDSmartDns())

fun OkHttpClient.Builder.dohNajalla() = dns(dohNajallaSmartDns())

fun OkHttpClient.Builder.dohShecan() = dns(dohShecanSmartDns())

fun OkHttpClient.Builder.dohLibreDNS() = dns(dohLibreDNSSmartDns())
