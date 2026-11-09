# Room, DataStore, Glance, Billing y kotlinx-serialization traen sus propias reglas de R8.
# Los receptores y la actividad se conservan por estar en el manifiesto.

# Los enums se guardan por nombre en Room y en los respaldos (valueOf): no renombrar sus constantes.
-keepclassmembers enum com.dosana.app.** { *; }

# Respaldos y rutas de navegación usan kotlinx-serialization: conservar sus serializadores.
-keep,includedescriptorclasses class com.dosana.app.**$$serializer { *; }
-keepclassmembers class com.dosana.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# Pilas de error legibles en Play Console (se sube el mapping.txt con cada versión).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
