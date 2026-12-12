# Realtime Database maps snapshots onto these classes by reflection
# (DataSnapshot#getValue(Class) and FirebaseUI adapters), so keep their
# no-arg constructors, fields and getters/setters.
-keep class com.blog01.greenhouse.model.** { *; }
