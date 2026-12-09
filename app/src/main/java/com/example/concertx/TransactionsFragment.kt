package com.example.concertx

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog

class TransactionsFragment : Fragment() {

    private lateinit var adapter: TransactionAdapter
    private lateinit var rvTransactions: RecyclerView
    private lateinit var layoutEmpty: View
    private lateinit var tvTxSummary: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_transactions, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        rvTransactions = view.findViewById(R.id.rvTransactions)
        layoutEmpty = view.findViewById(R.id.layoutEmptyTransactions)
        tvTxSummary = view.findViewById(R.id.tvTxSummary)

        view.findViewById<Button>(R.id.btnDiscoverConcerts).setOnClickListener {
            (activity as? HomeActivity)?.selectTab(R.id.nav_home)
        }

        rvTransactions.layoutManager = LinearLayoutManager(requireContext())
        adapter = TransactionAdapter(
            items = emptyList(),
            onCardClick = { item -> showTicketPassSheet(item) },
            onUpdateClick = { item, etQty -> handleUpdate(item, etQty) },
            onDeleteClick = { item -> confirmDelete(item) }
        )
        rvTransactions.adapter = adapter
        loadTransactions()
    }

    override fun onResume() {
        super.onResume()
        loadTransactions()
    }

    private fun showTicketPassSheet(item: TransactionWithConcert) {
        val ctx = requireContext()
        val sheet = BottomSheetDialog(ctx)
        val view = layoutInflater.inflate(R.layout.dialog_eticket_pass, null)

        val username = SessionManager.username(ctx).ifEmpty { "ConcertX Member" }
        val qty = item.transaction.quantity

        view.findViewById<TextView>(R.id.tvPassCode).text =
            "CONCERTX PASS • #CX-%04d".format(item.transaction.transactionId)
        view.findViewById<TextView>(R.id.tvPassTitle).text = item.concert.title
        view.findViewById<TextView>(R.id.tvPassArtist).text = item.concert.artist
        view.findViewById<TextView>(R.id.tvPassVenue).text =
            "${item.concert.venue}, ${item.concert.city}"
        view.findViewById<TextView>(R.id.tvPassDate).text = ConcertRepository.formatDate(item.concert.date)
        view.findViewById<TextView>(R.id.tvPassZone).text = item.transaction.zone?.label ?: "General admission"
        view.findViewById<TextView>(R.id.tvPassHolder).text = username
        view.findViewById<TextView>(R.id.tvPassAdmit).text = if (qty == 1) "1 ticket" else "$qty tickets"
        view.findViewById<Button>(R.id.btnClosePass).setOnClickListener { sheet.dismiss() }

        sheet.setContentView(view)
        sheet.show()
        sheet.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
    }

    private fun loadTransactions() {
        val userId = SessionManager.userId(requireContext())
        val list = ConcertRepository.getTransactionsForUser(userId)
        adapter.updateData(list)

        val totalTickets = ConcertRepository.getTotalTicketsForUser(userId)
        val totalSpent = ConcertRepository.getTotalSpentForUser(userId)
        val ticketLabel = if (totalTickets == 1) "1 ticket" else "$totalTickets tickets"
        tvTxSummary.text = "$ticketLabel • ${ConcertRepository.formatRupiah(totalSpent)}"

        val isEmpty = list.isEmpty()
        rvTransactions.visibility = if (isEmpty) View.GONE else View.VISIBLE
        val enteringEmpty = isEmpty && layoutEmpty.visibility != View.VISIBLE
        layoutEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE
        if (enteringEmpty) layoutEmpty.enterSoftly()

        (activity as? HomeActivity)?.refreshTransactionBadge()
    }

    private fun handleUpdate(item: TransactionWithConcert, etQty: EditText) {
        val raw = etQty.text.toString().trim()
        if (raw.isEmpty()) {
            etQty.error = "Quantity must be filled"
            etQty.requestFocus()
            return
        }
        val newQty = raw.toIntOrNull()
        if (newQty == null || newQty <= 0) {
            etQty.error = "Quantity must be greater than 0"
            etQty.requestFocus()
            return
        }
        val maxAllowed = item.concert.stock + item.transaction.quantity
        if (newQty > maxAllowed) {
            etQty.error = "Max available: $maxAllowed"
            etQty.requestFocus()
            return
        }

        if (ConcertRepository.updateTransactionQuantity(item.transaction.transactionId, newQty)) {
            Toast.makeText(requireContext(), "Ticket quantity updated", Toast.LENGTH_SHORT).show()
            loadTransactions()
        } else {
            etQty.error = "Failed to update quantity"
        }
    }

    private fun confirmDelete(item: TransactionWithConcert) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete Transaction")
            .setMessage("Are you sure you want to delete your ${item.concert.title} ticket order?")
            .setPositiveButton("Delete") { _, _ ->
                if (ConcertRepository.deleteTransaction(item.transaction.transactionId)) {
                    Toast.makeText(requireContext(), "Transaction deleted", Toast.LENGTH_SHORT).show()
                    loadTransactions()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
