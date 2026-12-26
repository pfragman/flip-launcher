// Compile-only shapes of Android classes the SDK leaves out; the phone has the real ones.
plugins {
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}
