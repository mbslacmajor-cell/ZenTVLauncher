package com.zentv.launcher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zentv.launcher.LauncherApp
import com.zentv.launcher.net.DnsResult
import com.zentv.launcher.net.DnsServer
import com.zentv.launcher.net.DnsTester
import com.zentv.launcher.net.PrivateDnsManager
import com.zentv.launcher.net.SpeedState
import com.zentv.launcher.net.SpeedTester
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class DnsUiState(
    val running: Boolean = false,
    val results: List<DnsResult> = emptyList(),
    val pending: List<DnsServer> = emptyList(),
    val currentPrivateDns: String? = null,
) {
    val fastest: DnsResult? get() = results.filter { it.medianMs != null && it.lossPct < 50 }.minByOrNull { it.medianMs!! }
}

class ToolsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as LauncherApp).container
    private val dnsTester = DnsTester()
    private val speedTester = SpeedTester(container.http)

    private val _dns = MutableStateFlow(DnsUiState(currentPrivateDns = PrivateDnsManager.currentHost(app)))
    val dns: StateFlow<DnsUiState> = _dns.asStateFlow()

    private val _speed = MutableStateFlow(SpeedState())
    val speed: StateFlow<SpeedState> = _speed.asStateFlow()

    private var dnsJob: Job? = null
    private var speedJob: Job? = null

    fun runDnsTest() {
        if (_dns.value.running) return
        val ctx = getApplication<Application>()
        val servers = (dnsTester.systemDnsServers(ctx) + dnsTester.servers).distinctBy { it.ip }
        _dns.update { it.copy(running = true, results = emptyList(), pending = servers) }
        dnsJob = viewModelScope.launch {
            val gate = Semaphore(3) // 3 serveurs testés en parallèle : rapide sans fausser les mesures
            servers.map { server ->
                async {
                    gate.withPermit {
                        val r = dnsTester.test(server)
                        _dns.update { s ->
                            s.copy(
                                results = (s.results + r).sortedWith(
                                    compareBy<DnsResult> { it.medianMs == null }.thenBy { it.medianMs ?: Double.MAX_VALUE }
                                ),
                                pending = s.pending - server,
                            )
                        }
                    }
                }
            }.awaitAll()
            _dns.update { it.copy(running = false) }
        }
    }

    /** Renvoie true si appliqué automatiquement, false si une procédure manuelle est nécessaire. */
    fun applyPrivateDns(host: String?): Boolean {
        val ctx = getApplication<Application>()
        if (!PrivateDnsManager.canApply(ctx)) return false
        val ok = PrivateDnsManager.apply(ctx, host)
        _dns.update { it.copy(currentPrivateDns = PrivateDnsManager.currentHost(ctx)) }
        return ok
    }

    fun runSpeedTest() {
        speedJob?.cancel()
        speedJob = viewModelScope.launch {
            speedTester.run().collect { _speed.value = it }
        }
    }

    fun cancelSpeedTest() {
        speedJob?.cancel()
        _speed.value = SpeedState()
    }

    override fun onCleared() {
        dnsJob?.cancel(); speedJob?.cancel()
    }
}
