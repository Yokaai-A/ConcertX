package com.example.concertx

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.DiffUtil
import androidx.core.widget.doAfterTextChanged

class TransactionAdapter(
    private var items: List<TransactionWithConcert>,
    private val onCardClick: (TransactionWithConcert) -> Unit,
    private val onUpdateClick: (TransactionWithConcert, EditText) -> Unit,
    private val onDeleteClick: (TransactionWithConcert) -> Unit
) : RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {

    class TransactionViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivPoster: ImageView = view.findViewById(R.id.ivPoster)
        val tvTicketCode: TextView = view.findViewById(R.id.tvTicketCode)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvVenue: TextView = view.findViewById(R.id.tvVenue)
        val tvDate: TextView = view.findViewById(R.id.tvDate)
        val tvZone: TextView = view.findViewById(R.id.tvTicketZone)
        val tvQuantity: TextView = view.findViewById(R.id.tvQuantity)
        val tvTotalPrice: TextView = view.findViewById(R.id.tvTotalPrice)
        val btnTxMinus: View = view.findViewById(R.id.btnTxMinus)
        val btnTxPlus: View = view.findViewById(R.id.btnTxPlus)
        val etUpdateQuantity: EditText = view.findViewById(R.id.etUpdateQuantity)
        val btnUpdate: Button = view.findViewById(R.id.btnUpdate)
        val btnDelete: Button = view.findViewById(R.id.btnDelete)

        init {
            etUpdateQuantity.doAfterTextChanged { etUpdateQuantity.error = null }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return TransactionViewHolder(view)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        val item = items[position]
        val qty = item.transaction.quantity

        holder.ivPoster.setImageResource(ConcertRepository.posterResId(item.concert.image))
        holder.tvTicketCode.text = "PASS #CX-%04d".format(item.transaction.transactionId)
        holder.tvTitle.text = item.concert.title
        holder.tvVenue.text = "${item.concert.venue}, ${item.concert.city}"
        holder.tvDate.text = ConcertRepository.formatDate(item.concert.date)
        holder.tvZone.text = "Zone: ${item.transaction.zone?.label ?: "General admission"}"
        holder.tvQuantity.text = if (qty == 1) "1 Ticket" else "$qty Tickets"
        holder.tvTotalPrice.text = ConcertRepository.formatRupiah(qty * item.concert.price)
        holder.etUpdateQuantity.setText("")
        holder.etUpdateQuantity.error = null

        holder.itemView.setOnClickListener {
            onCardClick(item)
        }

        holder.btnTxMinus.setOnClickListener {
            val current = holder.etUpdateQuantity.text.toString().trim().toIntOrNull() ?: qty
            val next = (current - 1).coerceAtLeast(1)
            holder.etUpdateQuantity.setText(next.toString())
            holder.etUpdateQuantity.error = null
        }

        holder.btnTxPlus.setOnClickListener {
            val current = holder.etUpdateQuantity.text.toString().trim().toIntOrNull() ?: qty
            val maxAllowed = item.concert.stock + qty
            val next = (current + 1).coerceAtMost(maxAllowed)
            holder.etUpdateQuantity.setText(next.toString())
            holder.etUpdateQuantity.error = null
        }

        holder.btnUpdate.setOnClickListener {
            onUpdateClick(item, holder.etUpdateQuantity)
        }
        holder.btnDelete.setOnClickListener {
            onDeleteClick(item)
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<TransactionWithConcert>) {
        val oldItems = items
        val changes = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = oldItems.size
            override fun getNewListSize() = newItems.size
            override fun areItemsTheSame(old: Int, new: Int) =
                oldItems[old].transaction.transactionId == newItems[new].transaction.transactionId
            override fun areContentsTheSame(old: Int, new: Int) = oldItems[old] == newItems[new]
        })
        items = newItems
        changes.dispatchUpdatesTo(this)
    }
}
