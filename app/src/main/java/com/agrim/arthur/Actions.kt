package com.agrim.arthur

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

object Actions {

    // Runs on the main thread. Returns what Arthur should say out loud.
    fun run(ctx: Context, cmd: Command, prefs: Prefs): String {
        return try {
            when (cmd.action) {
                "call" -> call(ctx, cmd.contact)
                "whatsapp" -> whatsapp(ctx, prefs, cmd.contact, cmd.message)
                "open_app" -> openApp(ctx, cmd.app)
                else -> cmd.text.ifBlank { "Sorry, I didn't catch that." }
            }
        } catch (e: Exception) {
            "Something went wrong with that."
        }
    }

    private fun has(ctx: Context, p: String) =
        ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun call(ctx: Context, who: String): String {
        if (!has(ctx, Manifest.permission.READ_CONTACTS)) return "I need the contacts permission."
        if (!has(ctx, Manifest.permission.CALL_PHONE)) return "I need the phone permission to make calls."
        val hit = Contacts.find(ctx, who) ?: return "I couldn't find $who in your contacts."
        val i = Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(hit.number)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return "Calling ${hit.name}"
    }

    private fun whatsapp(ctx: Context, prefs: Prefs, who: String, msg: String): String {
        if (!has(ctx, Manifest.permission.READ_CONTACTS)) return "I need the contacts permission."
        if (msg.isBlank()) return "What should I say to $who?"
        val hit = Contacts.find(ctx, who) ?: return "I couldn't find $who in your contacts."
        val num = waNumber(hit.number, prefs.countryCode)
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$num?text=" + Uri.encode(msg)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            if (installed(ctx, pkg)) {
                i.setPackage(pkg)
                break
            }
        }
        WhatsAppSendService.arm()
        ctx.startActivity(i)
        return "Messaging ${hit.name}"
    }

    private fun openApp(ctx: Context, name: String): String {
        val q = name.lowercase().trim()
        if (q.isBlank()) return "Which app?"
        val pm = ctx.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(main, 0)
        val match = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == q }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(q) }
            ?: return "I couldn't find an app called $name."
        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return "I couldn't open $name."
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(launch)
        return "Opening ${match.loadLabel(pm)}"
    }

    private fun installed(ctx: Context, pkg: String): Boolean =
        try {
            ctx.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: Exception) {
            false
        }

    // WhatsApp wants digits only, with the country code
    private fun waNumber(raw: String, cc: String): String {
        val d = raw.filter { it.isDigit() }
        return when {
            raw.trim().startsWith("+") -> d
            d.startsWith("00") -> d.drop(2)
            d.length == 10 -> cc + d
            d.startsWith("0") -> cc + d.drop(1)
            else -> d
        }
    }
}
