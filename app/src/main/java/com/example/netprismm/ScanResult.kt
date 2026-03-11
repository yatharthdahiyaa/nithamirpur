package com.example.netprismm

sealed class ScanResult {
    object Safe : ScanResult()
    data class Threat(val reason: String) : ScanResult()
}
