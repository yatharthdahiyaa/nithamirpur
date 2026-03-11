package com.example.netprismm.service

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build

object AppLegitimacyChecker {

    data class AppProfile(
        val packageName: String,
        val appName: String,
        val installSource: String,      // Play Store / APK sideload / ADB
        val isSystemApp: Boolean,
        val firstInstallTime: Long,
        val lastUpdateTime: Long,
        val requestedPermissions: List<String>,
        val dangerousPermissions: List<String>,
        val isPlayStoreApp: Boolean,
        val installerPackage: String?,
        val riskScore: Int,
        val riskReasons: List<String>
    )

    fun profileApp(context: Context, packageName: String): AppProfile {
        val pm = context.packageManager
        val reasons = mutableListOf<String>()
        var riskScore = 0

        val packageInfo = try {
            pm.getPackageInfo(
                packageName,
                PackageManager.GET_PERMISSIONS or
                PackageManager.GET_META_DATA
            )
        } catch (e: Exception) {
            return AppProfile(packageName, "Unknown", "Unknown",
                false, 0, 0, emptyList(), emptyList(),
                false, null, 100,
                listOf("App package not found — may be malware"))
        }

        val appInfo = packageInfo.applicationInfo
        val appName = try {
            if (appInfo != null) {
                pm.getApplicationLabel(appInfo).toString()
            } else {
                packageName
            }
        } catch (e: Exception) {
            packageName
        }

        // ─── CHECK 1: Install Source ───────────────────────────
        val installerPackage = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(packageName)
            }
        } catch (e: Exception) { null }

        val isPlayStoreApp = installerPackage in listOf(
            "com.android.vending",           // Google Play Store
            "com.google.android.feedback",   // Play Store (older)
            "com.amazon.venezia",            // Amazon App Store
            "com.samsung.android.app.store"  // Samsung Galaxy Store
        )

        val installSource = when (installerPackage) {
            "com.android.vending"            -> "Google Play Store ✅"
            "com.amazon.venezia"             -> "Amazon App Store ✅"
            "com.samsung.android.app.store"  -> "Samsung Galaxy Store ✅"
            null                             -> "Unknown / ADB Install ⚠"
            else                             -> "Sideloaded APK: $installerPackage ⚠"
        }

        if (appInfo != null && !isPlayStoreApp && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0) {
            riskScore += 30
            reasons.add("⚠ Not installed from official app store")
        }

        // ─── CHECK 2: System App ───────────────────────────────
        val isSystemApp = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

        // ─── CHECK 3: Dangerous Permissions ───────────────────
        val permissionScore = getPermissionRiskScore(pm, packageName)
        riskScore += permissionScore

        val allPermissions = packageInfo.requestedPermissions?.toList() ?: emptyList()
        val dangerousPermissions = mutableListOf<String>()

        val highRiskPerms = mapOf(
            Manifest.permission.READ_CONTACTS to "Reads your contacts",
            Manifest.permission.READ_CALL_LOG to "Reads call history",
            Manifest.permission.RECORD_AUDIO to "Can record microphone",
            Manifest.permission.ACCESS_FINE_LOCATION to "Precise GPS location",
            Manifest.permission.READ_SMS to "Reads your SMS messages",
            Manifest.permission.CAMERA to "Can access camera",
            Manifest.permission.READ_EXTERNAL_STORAGE to "Reads all your files",
            Manifest.permission.WRITE_EXTERNAL_STORAGE to "Writes to your files"
        )

        allPermissions.forEach { perm ->
            highRiskPerms[perm]?.let { desc ->
                dangerousPermissions.add("$perm → $desc")
            }
        }

        if (permissionScore >= 40) {
            reasons.add("🚨 High-risk permission profile detected")
        }
        if (dangerousPermissions.size > 5) {
            reasons.add("⚠ Requests ${dangerousPermissions.size} dangerous permissions")
        }

        // ─── CHECK 4: App Age ──────────────────────────────────
        val installAge = System.currentTimeMillis() - packageInfo.firstInstallTime
        val ageHours = installAge / (1000 * 60 * 60)

        if (ageHours in 0..24 && !isSystemApp) {
            riskScore += 15
            reasons.add("⚠ App installed less than 24 hours ago")
        }

        if (reasons.isEmpty() && riskScore < 20) {
            reasons.add("✅ No suspicious characteristics found")
        }

        return AppProfile(
            packageName = packageName,
            appName = appName,
            installSource = installSource,
            isSystemApp = isSystemApp,
            firstInstallTime = packageInfo.firstInstallTime,
            lastUpdateTime = packageInfo.lastUpdateTime,
            requestedPermissions = allPermissions,
            dangerousPermissions = dangerousPermissions,
            isPlayStoreApp = isPlayStoreApp,
            installerPackage = installerPackage,
            riskScore = riskScore.coerceIn(0, 100),
            riskReasons = reasons
        )
    }

    private fun getPermissionRiskScore(
        pm: PackageManager,
        packageName: String
    ): Int {
        return try {
            // ✅ Use correct flag for SDK 33+
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(
                        PackageManager.GET_PERMISSIONS.toLong()
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }

            val perms = packageInfo.requestedPermissions?.toList()
                ?: return 0  // null = no permissions declared

            var score = 0

            val hasCam  = "android.permission.CAMERA" in perms
            val hasMic  = "android.permission.RECORD_AUDIO" in perms
            val hasLoc  = "android.permission.ACCESS_FINE_LOCATION" in perms
            val hasSms  = "android.permission.READ_SMS" in perms
            val hasCalls = "android.permission.READ_CALL_LOG" in perms
            val hasContacts = "android.permission.READ_CONTACTS" in perms
            val hasStorage = "android.permission.READ_EXTERNAL_STORAGE" in perms ||
                    "android.permission.READ_MEDIA_IMAGES" in perms

            // Stalkerware combo
            if (hasCam && hasMic && hasLoc) score += 40
            // SMS harvester
            if (hasSms && hasContacts) score += 35
            // Call spy
            if (hasCalls && hasSms) score += 30
            // Individual risky perms
            if (hasSms) score += 15
            if (hasCalls) score += 10
            if (hasMic) score += 8
            if (hasStorage && hasMic) score += 10

            score.coerceIn(0, 60)
        } catch (e: Exception) {
            0
        }
    }
}
