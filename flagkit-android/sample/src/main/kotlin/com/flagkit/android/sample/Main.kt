package com.flagkit.android.sample

import com.flagkit.android.FlagkitClient

fun main() {
    val base = System.getenv("FLAGKIT_BASE_URL") ?: "http://localhost:8080"
    val key = System.getenv("FLAGKIT_ENVIRONMENT_KEY") ?: "ser.37633162383866352d37"
    print("FLAGKIT")
    println(FlagkitClient(base, key).getFeatureFlags())
}

fun test(){

}