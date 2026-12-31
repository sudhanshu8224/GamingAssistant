package com.example.gamingassistant

import org.json.JSONObject

/** Conservative baseline policy. It emits only high-level intents; game adapters must validate/map them. */
object AiDecisionEngine {
    data class Decision(val action: String, val reason: String)

    fun decide(state: JSONObject): Decision? {
        if (!state.optBoolean("inMatch", false)) return null
        val health = state.optDouble("health", -1.0)
        val maxHealth = state.optDouble("maxHealth", -1.0)
        val enemies = state.optBoolean("enemyVisible", false)
        val ammo = state.optInt("ammo", -1)
        val zone = state.optString("safeZoneStatus", "unknown").lowercase()

        if (health >= 0 && maxHealth > 0 && health / maxHealth <= 0.30) {
            return Decision("seek_cover_and_heal", "Health is critically low")
        }
        if (zone.contains("outside") || zone.contains("shrinking")) {
            return Decision("move_to_safe_zone", "Safe-zone pressure detected")
        }
        if (enemies && (ammo < 0 || ammo > 0)) {
            return Decision("engage_visible_target", "Visible target and ammunition available")
        }
        return Decision("seek_cover", "No urgent threat; prefer a defensive position")
    }
}
