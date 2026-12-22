package org.stypox.dicio.skills.messaging

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import com.google.protobuf.InvalidProtocolBufferException
import java.io.InputStream
import java.io.OutputStream

object SkillSettingsMessagingSerializer : Serializer<SkillSettingsMessaging> {
    override val defaultValue: SkillSettingsMessaging = SkillSettingsMessaging.getDefaultInstance()

    override suspend fun readFrom(input: InputStream): SkillSettingsMessaging {
        try {
            return SkillSettingsMessaging.parseFrom(input)
        } catch (exception: InvalidProtocolBufferException) {
            throw CorruptionException("Cannot read proto", exception)
        }
    }

    override suspend fun writeTo(t: SkillSettingsMessaging, output: OutputStream) {
        t.writeTo(output)
    }
}
