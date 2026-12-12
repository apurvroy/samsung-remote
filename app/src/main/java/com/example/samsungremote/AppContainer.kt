package com.example.samsungremote

import android.content.Context
import android.util.Log
import com.example.samsungremote.ir.ConsumerIrHardware
import com.example.samsungremote.ir.DefaultIrRemoteController
import com.example.samsungremote.network.AndroidLocalNetwork
import com.example.samsungremote.network.SharedPreferencesTvConnectionStore
import com.example.samsungremote.network.TvAutoConnector
import com.example.samsungremote.network.UdpSsdpSearch
import com.example.samsungremote.network.WakeOnLan
import com.example.samsungremote.network.WifiTvRemote
import com.example.samsungremote.network.samsung.SamsungLanDiscovery
import com.example.samsungremote.network.samsung.SamsungTvRemote
import com.example.samsungremote.profile.BuiltInTvProfileRepository
import com.example.samsungremote.protocol.IrProtocolRegistry
import com.example.samsungremote.remote.CommandRouter
import com.example.samsungremote.remote.RemoteRepository

/** Manual dependency graph; small enough that a DI framework would be overkill. */
class AppContainer(context: Context) {

    /** IR: buttons → Samsung32/NEC → ConsumerIrManager. */
    val remoteRepository: RemoteRepository = RemoteRepository(
        profiles = BuiltInTvProfileRepository(),
        protocols = IrProtocolRegistry(),
        controller = DefaultIrRemoteController(ConsumerIrHardware(context)),
    )

    private val store = SharedPreferencesTvConnectionStore(context)

    private val localNetwork = AndroidLocalNetwork(context)

    private val discovery = SamsungLanDiscovery(localNetwork, ssdp = UdpSsdpSearch())

    /** Wi-Fi: the TV's network API, the main way buttons reach the TV. */
    val wifiRemote: WifiTvRemote = SamsungTvRemote(
        store,
        deviceInfo = discovery,
        log = { if (BuildConfig.DEBUG) Log.i("SamsungTv", it) },
    )

    val autoConnector = TvAutoConnector(wifiRemote, discovery, store)

    val commandRouter = CommandRouter(remoteRepository, wifiRemote, store, WakeOnLan(localNetwork))

    val connectionStore = store
}
