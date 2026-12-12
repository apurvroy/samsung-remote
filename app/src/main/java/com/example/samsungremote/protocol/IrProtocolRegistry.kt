package com.example.samsungremote.protocol

/** Looks up the encoder for a profile's protocol. Register new protocols here. */
class IrProtocolRegistry(protocols: List<IrProtocol> = listOf(NecProtocol, Samsung32Protocol)) {

    private val byType: Map<IrProtocolType, IrProtocol> = protocols.associateBy { it.type }

    operator fun get(type: IrProtocolType): IrProtocol? = byType[type]
}
