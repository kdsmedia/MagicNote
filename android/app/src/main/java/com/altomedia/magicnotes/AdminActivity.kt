package com.altomedia.magicnotes

import android.content.DialogInterface
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.altomedia.magicnotes.databinding.ActivityAdminBinding
import com.altomedia.magicnotes.util.AdminAltoConfig
import com.altomedia.magicnotes.util.AdminAltoKey
import com.altomedia.magicnotes.util.AdminStore
import com.altomedia.magicnotes.util.AdminUser
import com.altomedia.magicnotes.util.AuthManager
import com.altomedia.magicnotes.util.CloudStore
import com.altomedia.magicnotes.util.applyEdgeToEdge
import com.google.firebase.auth.FirebaseAuth
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AdminActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAdminBinding
    private var altoConfig: AdminAltoConfig? = null
    private var loadingAlto = false
    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        if (!AdminStore.isAdmin(auth.currentUser)) finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AdminStore.isAdmin()) {
            toast(getString(R.string.admin_admin_only))
            finish()
            return
        }
        binding = ActivityAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyEdgeToEdge(binding.root)
        binding.adminSubtitle.text = getString(R.string.admin_panel_subtitle, AdminStore.ADMIN_EMAIL)
        binding.btnAdminBack.setOnClickListener { finish() }
        binding.btnAdminNotes.setOnClickListener { finish() }
        binding.btnAdminNotesBottom.setOnClickListener { finish() }
        binding.btnAdminLogout.setOnClickListener { confirmLogout() }
        binding.btnAdminLogoutBottom.setOnClickListener { confirmLogout() }
        binding.btnAdminRefresh.setOnClickListener { loadAll() }
        binding.btnAddAltoKey.setOnClickListener { showAltoKeyDialog(null) }
        binding.btnSaveAlto.setOnClickListener { saveAlto() }
        binding.altoEnabled.setOnCheckedChangeListener { _, _ -> markAltoUnsaved() }
        binding.altoModel.doAfterTextChanged { markAltoUnsaved() }
        binding.altoPrompt.doAfterTextChanged { markAltoUnsaved() }
        loadAll()
    }

    override fun onStart() {
        super.onStart()
        if (!::binding.isInitialized) return
        try {
            FirebaseAuth.getInstance().addAuthStateListener(authStateListener)
        } catch (_: IllegalStateException) {
            finish()
        }
    }

    override fun onStop() {
        if (::binding.isInitialized) {
            try {
                FirebaseAuth.getInstance().removeAuthStateListener(authStateListener)
            } catch (_: IllegalStateException) {
                // Firebase is not available; the activity is already closing.
            }
        }
        super.onStop()
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.admin_logout_title)
            .setMessage(R.string.admin_logout_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.admin_logout) { _, _ ->
                AuthManager.signOut()
                toast(getString(R.string.cloud_logged_out))
                finish()
            }
            .show()
    }

    private fun loadAll() {
        loadUsers()
        loadAlto()
    }

    private fun loadUsers() {
        binding.adminStatus.text = getString(R.string.admin_loading)
        lifecycleScope.launch {
            try {
                val users = withContext(Dispatchers.IO) { AdminStore.users() }
                renderUsers(users)
                val active = users.count { !it.disabled }
                binding.adminUsersSummary.text = getString(
                    R.string.admin_users_summary,
                    users.size,
                    active
                )
                binding.adminStatus.text = ""
            } catch (error: Exception) {
                binding.adminStatus.text = getString(
                    R.string.admin_load_failed,
                    error.message ?: getString(R.string.update_failed)
                )
            }
        }
    }

    private fun renderUsers(users: List<AdminUser>) {
        binding.adminUserList.removeAllViews()
        if (users.isEmpty()) {
            binding.adminUserList.addView(emptyText(getString(R.string.admin_users_empty)))
            return
        }
        users.forEach { user -> binding.adminUserList.addView(userCard(user)) }
    }

    private fun userCard(user: AdminUser): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_admin_card)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        header.addView(
            TextView(this).apply {
                text = user.email.ifBlank { user.uid }
                textSize = 15f
                setTextColor(color(R.color.magicnote_ink))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        header.addView(
            TextView(this).apply {
                text = getString(
                    if (user.disabled) R.string.admin_user_status_inactive
                    else R.string.admin_user_status_active
                )
                textSize = 11f
                setTextColor(
                    color(if (user.disabled) R.color.magicnote_muted else R.color.magicnote_purple)
                )
            }
        )
        card.addView(header)

        card.addView(detailText(getString(
            R.string.admin_user_meta,
            user.noteCount,
            formatDate(user.lastSeenAt)
        )))
        val primaryActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }
        primaryActions.addView(actionButton(
            getString(
                if (user.disabled) R.string.admin_user_enable
                else R.string.admin_user_disable
            ),
            color(R.color.magicnote_purple)
        ) {
            setUserDisabled(user)
        })
        card.addView(primaryActions)

        card.addView(actionButton(
            getString(R.string.admin_user_delete),
            color(0xFFB3261E.toInt())
        ) {
            confirmDeleteUser(user)
        })
        return card
    }

    private fun setUserDisabled(user: AdminUser) {
        if (user.uid == CloudStore.user()?.uid) {
            toast(getString(R.string.admin_self_protected))
            return
        }
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    AdminStore.setUserDisabled(user.uid, !user.disabled)
                }
                toast(getString(R.string.admin_user_updated))
                loadUsers()
            } catch (error: Exception) {
                toast(getString(
                    R.string.admin_action_failed,
                    error.message ?: getString(R.string.update_failed)
                ))
            }
        }
    }

    private fun confirmDeleteUser(user: AdminUser) {
        if (user.uid == CloudStore.user()?.uid) {
            toast(getString(R.string.admin_self_protected))
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.admin_user_delete_title)
            .setMessage(getString(
                R.string.admin_user_delete_message,
                user.email.ifBlank { user.uid }
            ))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) { AdminStore.clearUserProfile(user.uid) }
                        toast(getString(R.string.admin_user_deleted))
                        loadUsers()
                    } catch (error: Exception) {
                        toast(getString(
                            R.string.admin_action_failed,
                            error.message ?: getString(R.string.update_failed)
                        ))
                    }
                }
            }
            .show()
    }

    private fun loadAlto() {
        binding.altoStatus.text = getString(R.string.admin_loading)
        lifecycleScope.launch {
            try {
                val config = withContext(Dispatchers.IO) { AdminStore.loadAlto() }
                altoConfig = config
                loadingAlto = true
                binding.altoEnabled.isChecked = config.enabled
                binding.altoModel.setText(config.model)
                binding.altoPrompt.setText(config.systemPrompt)
                loadingAlto = false
                renderAltoKeys()
                binding.altoStatus.text = ""
            } catch (error: Exception) {
                binding.altoStatus.text = getString(
                    R.string.admin_load_failed,
                    error.message ?: getString(R.string.update_failed)
                )
            }
        }
    }

    private fun renderAltoKeys() {
        binding.altoKeyList.removeAllViews()
        val keys = altoConfig?.keys.orEmpty()
        if (keys.isEmpty()) {
            binding.altoKeyList.addView(emptyText(getString(R.string.admin_alto_empty)))
            return
        }
        keys.forEach { key -> binding.altoKeyList.addView(altoKeyCard(key)) }
    }

    private fun altoKeyCard(key: AdminAltoKey): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_admin_card)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        header.addView(
            TextView(this).apply {
                text = key.label.ifBlank { getString(R.string.admin_alto_key_label) }
                textSize = 14f
                setTextColor(color(R.color.magicnote_ink))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        header.addView(
            TextView(this).apply {
                text = getString(
                    if (key.active) R.string.admin_alto_key_active_badge
                    else R.string.admin_alto_key_inactive_badge
                )
                textSize = 11f
                setTextColor(
                    color(if (key.active) R.color.magicnote_purple else R.color.magicnote_muted)
                )
            }
        )
        card.addView(header)
        card.addView(detailText(maskKey(key.key)))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        }
        actions.addView(actionButton(
            getString(
                if (key.active) R.string.admin_alto_key_toggle_off
                else R.string.admin_alto_key_toggle_on
            ),
            color(R.color.magicnote_purple)
        ) {
            key.active = !key.active
            markAltoUnsaved()
            renderAltoKeys()
        })
        actions.addView(actionButton(
            getString(R.string.admin_alto_key_edit),
            color(R.color.magicnote_ink)
        ) {
            showAltoKeyDialog(key)
        })
        actions.addView(actionButton(
            getString(R.string.admin_alto_key_delete),
            color(0xFFB3261E.toInt())
        ) {
            confirmDeleteAltoKey(key)
        })
        card.addView(actions)
        return card
    }

    private fun showAltoKeyDialog(existing: AdminAltoKey?) {
        val config = altoConfig ?: return
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        val labelInput = EditText(this).apply {
            hint = getString(R.string.admin_alto_key_label)
            setText(existing?.label.orEmpty())
            background = AppCompatResources.getDrawable(this@AdminActivity, R.drawable.bg_search)
            setPadding(dp(14), 0, dp(14), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            )
        }
        val keyInput = EditText(this).apply {
            hint = getString(R.string.admin_alto_key_value)
            setText(existing?.key.orEmpty())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            background = AppCompatResources.getDrawable(this@AdminActivity, R.drawable.bg_search)
            setPadding(dp(14), 0, dp(14), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply { topMargin = dp(10) }
        }
        val activeInput = CheckBox(this).apply {
            text = getString(R.string.admin_alto_key_active)
            isChecked = existing?.active ?: true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        container.addView(labelInput)
        container.addView(keyInput)
        container.addView(activeInput)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(
                if (existing == null) R.string.admin_alto_key_add_title
                else R.string.admin_alto_key_edit_title
            )
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val label = labelInput.text?.toString()?.trim().orEmpty()
                val value = keyInput.text?.toString()?.trim().orEmpty()
                if (label.isBlank() || value.isBlank()) {
                    toast(getString(R.string.admin_alto_key_invalid))
                    return@setOnClickListener
                }
                try {
                    if (existing == null) {
                        val keys = config.keys.toMutableList().apply {
                            add(
                                AdminAltoKey(
                                    id = UUID.randomUUID().toString(),
                                    label = label,
                                    key = value,
                                    active = activeInput.isChecked
                                )
                            )
                        }
                        altoConfig = config.copy(keys = keys)
                    } else {
                        existing.label = label
                        existing.key = value
                        existing.active = activeInput.isChecked
                    }
                    markAltoUnsaved()
                    renderAltoKeys()
                    dialog.dismiss()
                } catch (error: Exception) {
                    Log.e("AdminActivity", "Gagal menambahkan kunci ALTO", error)
                    toast(getString(
                        R.string.admin_action_failed,
                        error.message ?: getString(R.string.update_failed)
                    ))
                }
            }
        }
        dialog.show()
    }

    private fun confirmDeleteAltoKey(key: AdminAltoKey) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.admin_alto_key_delete_title)
            .setMessage(getString(R.string.admin_alto_key_delete_message, key.label))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                altoConfig?.keys?.remove(key)
                markAltoUnsaved()
                renderAltoKeys()
            }
            .show()
    }

    private fun saveAlto() {
        val config = altoConfig ?: return
        config.enabled = binding.altoEnabled.isChecked
        config.model = binding.altoModel.text?.toString().orEmpty()
        config.systemPrompt = binding.altoPrompt.text?.toString().orEmpty()
        if (config.keys.any { it.label.isBlank() || it.key.isBlank() }) {
            toast(getString(R.string.admin_alto_key_invalid))
            return
        }
        binding.btnSaveAlto.isEnabled = false
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { AdminStore.saveAlto(config) }
                binding.altoStatus.text = getString(R.string.admin_alto_saved)
            } catch (error: Exception) {
                Log.e("AdminActivity", "Gagal menyimpan konfigurasi ALTO", error)
                binding.altoStatus.text = getString(
                    R.string.admin_action_failed,
                    error.message ?: getString(R.string.update_failed)
                )
            } finally {
                binding.btnSaveAlto.isEnabled = true
            }
        }
    }

    private fun markAltoUnsaved() {
        if (altoConfig == null || loadingAlto) return
        binding.altoStatus.text = getString(R.string.admin_alto_unsaved)
    }

    private fun detailText(value: String): TextView =
        TextView(this).apply {
            text = value
            textSize = 12f
            setTextColor(color(R.color.magicnote_muted))
            setPadding(0, dp(4), 0, 0)
        }

    private fun emptyText(value: String): TextView =
        TextView(this).apply {
            text = value
            textSize = 13f
            setTextColor(color(R.color.magicnote_muted))
            setPadding(0, dp(8), 0, dp(8))
        }

    private fun actionButton(
        label: String,
        tint: Int,
        enabled: Boolean = true,
        onClick: () -> Unit
    ): MaterialButton =
        MaterialButton(
            this,
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = label
            textSize = 11f
            isAllCaps = false
            minHeight = dp(36)
            minimumHeight = dp(36)
            insetTop = 0
            insetBottom = 0
            setPadding(dp(10), 0, dp(10), 0)
            setTextColor(tint)
            strokeColor = ColorStateList.valueOf(tint)
            strokeWidth = dp(1)
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.4f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
                topMargin = dp(8)
            }
            setOnClickListener { onClick() }
        }

    private fun maskKey(value: String): String =
        if (value.length <= 8) "••••••••"
        else "${value.take(4)}••••${value.takeLast(4)}"

    private fun formatDate(value: Long): String =
        if (value <= 0L) "—"
        else SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(value))

    private fun color(id: Int): Int = ContextCompat.getColor(this, id)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
