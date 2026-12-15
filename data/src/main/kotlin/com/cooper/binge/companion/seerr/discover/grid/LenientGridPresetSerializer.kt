package com.cooper.binge.companion.seerr.discover.grid

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.serializer

/**
 * [GridPreset] as a saved route holds it, with a preset this version no longer has read as [GridPreset.Popular]. Trending and the
 * watchlist left the presets for their own list screen (#3221), so a back stack saved by the version before, held across an update, opens
 * on the Discover grid and does not fail to restore. It goes through the encoder and decoder, not the sealed serializer directly, so
 * a format that writes a sealed type its own way (JSON's class discriminator) still does.
 */
object LenientGridPresetSerializer : KSerializer<GridPreset> {
    private val known = serializer<GridPreset>()

    override val descriptor: SerialDescriptor = known.descriptor

    override fun serialize(
        encoder: Encoder,
        value: GridPreset,
    ) = encoder.encodeSerializableValue(known, value)

    override fun deserialize(decoder: Decoder): GridPreset =
        if (decoder is JsonDecoder) {
            // A streaming JSON decoder cannot be put back after a failure part way into a value, so the value is read whole first.
            val element = decoder.decodeJsonElement()
            try {
                decoder.json.decodeFromJsonElement(known, element)
            } catch (_: SerializationException) {
                GridPreset.Popular
            }
        } else {
            try {
                decoder.decodeSerializableValue(known)
            } catch (_: SerializationException) {
                GridPreset.Popular
            }
        }
}
