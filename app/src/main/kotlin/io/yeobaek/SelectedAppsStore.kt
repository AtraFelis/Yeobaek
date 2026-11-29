package io.yeobaek

import android.content.Context

internal class SelectedAppsStore(context: Context) {
    private val preferences = context.getSharedPreferences("managed_apps", Context.MODE_PRIVATE)

    fun containsSelection(): Boolean = preferences.contains(KEY)

    fun read(): Set<String>? = try {
        preferences.getStringSet(KEY, emptySet())?.toSet().orEmpty()
    } catch (_: ClassCastException) {
        null
    }

    fun write(packageNames: Set<String>): Boolean {
        val editor = preferences.edit()
        if (packageNames.isEmpty()) editor.remove(KEY) else editor.putStringSet(KEY, packageNames.toSet())
        // Apply or delete the confirmed list before allowing another query.
        return editor.commit()
    }

    private companion object {
        const val KEY = "package_names"
    }
}
