package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment

class ProfileFragment : Fragment() {

    private lateinit var tvStatOrders: TextView
    private lateinit var tvStatTickets: TextView
    private lateinit var tvStatSpent: TextView
    private lateinit var tvMemberTier: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_profile, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val ctx = requireContext()
        val username = SessionManager.username(ctx).ifEmpty { "ConcertX User" }
        val email = SessionManager.email(ctx).ifEmpty { "-" }
        val phone = SessionManager.phone(ctx).ifEmpty { "-" }

        view.findViewById<TextView>(R.id.tvAvatarInitial).text =
            username.firstOrNull()?.uppercaseChar()?.toString() ?: "C"
        view.findViewById<TextView>(R.id.tvProfileUsernameHeader).text = username
        view.findViewById<TextView>(R.id.tvUsername).text = username
        view.findViewById<TextView>(R.id.tvEmail).text = email
        view.findViewById<TextView>(R.id.tvPhone).text = phone

        tvStatOrders = view.findViewById(R.id.tvStatOrders)
        tvStatTickets = view.findViewById(R.id.tvStatTickets)
        tvStatSpent = view.findViewById(R.id.tvStatSpent)
        tvMemberTier = view.findViewById(R.id.tvMemberTier)
        view.findViewById<View>(R.id.btnOpenSaved).setOnClickListener {
            startActivity(Intent(ctx, SavedConcertsActivity::class.java))
        }
        refreshStats()

        view.findViewById<Button>(R.id.btnViewMyTickets).setOnClickListener {
            (activity as? HomeActivity)?.selectTab(R.id.nav_transactions)
        }

        view.findViewById<Button>(R.id.btnSupportFaq).setOnClickListener {
            val savedCount = ConcertRepository.getSavedCount(SessionManager.userId(ctx))
            AlertDialog.Builder(ctx)
                .setTitle("ConcertX Help & FAQ")
                .setMessage(
                    "• Order Details: Open My Tickets and tap any ticket card to see the concert, ticket holder, and quantity.\n\n" +
                        "• Modify Order: Adjust ticket quantity directly in My Tickets using Update or cancel anytime via Delete.\n\n" +
                        "• Saved Concerts: You have $savedCount saved concert(s). Open Saved from Home or Profile to search and sort your collection. Tap a concert to view it, or its heart to remove it."
                )
                .setPositiveButton("Got it", null)
                .show()
        }

        view.findViewById<Button>(R.id.btnLogout).setOnClickListener {
            AlertDialog.Builder(ctx)
                .setTitle("Logout")
                .setMessage("Are you sure you want to log out of ConcertX?")
                .setPositiveButton("Logout") { _, _ ->
                    SessionManager.logout(ctx)
                    startActivity(Intent(ctx, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStats()
    }

    private fun refreshStats() {
        val userId = SessionManager.userId(requireContext())
        val orders = ConcertRepository.getTransactionsForUser(userId).size
        val tickets = ConcertRepository.getTotalTicketsForUser(userId)
        val spent = ConcertRepository.getTotalSpentForUser(userId)

        tvStatOrders.text = orders.toString()
        tvStatTickets.text = tickets.toString()
        tvStatSpent.text = "${ConcertRepository.formatRupiah(spent)} total booked"
        tvMemberTier.text = "ConcertX member"
        val count = ConcertRepository.getSavedCount(userId)
        view?.findViewById<TextView>(R.id.tvSavedCount)?.text = "$count saved"
    }
}
