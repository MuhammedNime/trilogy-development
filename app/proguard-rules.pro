# Preserve JNI-bound method names if release shrinking is enabled later.
-keepclasseswithmembers class iq.alawi.trilogy.Arena {
    native <methods>;
}
