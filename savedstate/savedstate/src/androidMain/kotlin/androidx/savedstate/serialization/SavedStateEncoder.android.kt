/*
 * Copyright 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package androidx.savedstate.serialization

import android.os.IBinder
import android.os.Parcelable
import androidx.savedstate.serialization.serializers.CharSequenceArraySerializer
import androidx.savedstate.serialization.serializers.CharSequenceListSerializer
import androidx.savedstate.serialization.serializers.CharSequenceSerializer
import androidx.savedstate.serialization.serializers.DefaultJavaSerializableSerializer
import androidx.savedstate.serialization.serializers.DefaultParcelableSerializer
import androidx.savedstate.serialization.serializers.IBinderSerializer
import androidx.savedstate.serialization.serializers.ParcelableArraySerializer
import androidx.savedstate.serialization.serializers.ParcelableListSerializer
import androidx.savedstate.serialization.serializers.SparseParcelableArraySerializer
import java.io.Serializable as JavaSerializable
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.StructureKind

@Suppress("UNCHECKED_CAST")
internal actual fun <T> SavedStateEncoder.encodeFormatSpecificTypesOnPlatform(
    strategy: SerializationStrategy<T>,
    value: T,
): Boolean {
    val descriptor = strategy.descriptor
    // This function runs for every value passed to `encodeSerializableValue`, and `when` over a
    // descriptor is a linear chain of structural `SerialDescriptor.equals` calls. For list-like
    // descriptors that comparison recurses into the element descriptor before it reaches the cheap
    // `serialName` check, so a value that matches nothing still pays for the whole chain.
    //
    // Every descriptor handled below is either polymorphic (`PolymorphicKind.OPEN`), an
    // array/list (`StructureKind.LIST`), or the `SparseArray` surrogate (`StructureKind.CLASS`
    // with a known serial name). Filtering on `kind` first lets everything else - notably every
    // user `@Serializable` class - bail out after a single comparison.
    //
    // Keep in sync with the descriptors below when adding a new one; the round-trip cases in
    // `SavedStateCodecAndroidTest.canUseBuiltInSerializersAutomatically` cover all of them, so a
    // descriptor of an unlisted kind fails there rather than silently falling back.
    when (descriptor.kind) {
        PolymorphicKind.OPEN,
        StructureKind.LIST -> {}
        StructureKind.CLASS ->
            if (descriptor.serialName != sparseArraySurrogateSerialName) return false
        else -> return false
    }
    when (descriptor) {
        polymorphicCharSequenceDescriptor ->
            CharSequenceSerializer.serialize(this, value as CharSequence)
        polymorphicParcelableDescriptor ->
            DefaultParcelableSerializer.serialize(this, value as Parcelable)
        polymorphicJavaSerializableDescriptor ->
            DefaultJavaSerializableSerializer.serialize(this, value as JavaSerializable)
        polymorphicIBinderDescriptor -> IBinderSerializer.serialize(this, value as IBinder)
        charSequenceArrayDescriptor,
        polymorphicCharSequenceArrayDescriptor,
        nullablePolymorphicCharSequenceArrayDescriptor ->
            CharSequenceArraySerializer.serialize(this, value as Array<CharSequence>)
        charSequenceListDescriptor,
        polymorphicCharSequenceListDescriptor,
        nullablePolymorphicCharSequenceListDescriptor ->
            CharSequenceListSerializer.serialize(this, value as List<CharSequence>)
        parcelableArrayDescriptor,
        polymorphicParcelableArrayDescriptor,
        nullablePolymorphicParcelableArrayDescriptor ->
            ParcelableArraySerializer.serialize(this, value as Array<Parcelable>)
        parcelableListDescriptor,
        polymorphicParcelableListDescriptor,
        nullablePolymorphicParcelableListDescriptor ->
            ParcelableListSerializer.serialize(this, value as List<Parcelable>)
        sparseParcelableArrayDescriptor,
        polymorphicSparseParcelableArrayDescriptor,
        nullablePolymorphicSparseParcelableArrayDescriptor ->
            SparseParcelableArraySerializer.serialize(
                this,
                value as android.util.SparseArray<Parcelable>,
            )
        else -> return false
    }
    return true
}
