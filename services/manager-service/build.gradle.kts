plugins { alias(libs.plugins.agp.lib) }

android {
    buildFeatures { aidl = true }

    buildTypes { release { isMinifyEnabled = false } }

    namespace = "org.matrix.vector.managerservice"

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
}

dependencies { api(libs.rikkax.parcelablelist) }
