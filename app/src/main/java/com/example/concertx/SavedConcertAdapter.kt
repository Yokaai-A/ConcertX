package com.example.concertx

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.DiffUtil

class SavedConcertAdapter(
    private val open: (Concert) -> Unit,
    private val remove: (Concert) -> Unit
) : ListAdapter<Concert, SavedConcertAdapter.Holder>(object : DiffUtil.ItemCallback<Concert>() {
    override fun areItemsTheSame(old: Concert, new: Concert) = old.concertId == new.concertId
    override fun areContentsTheSame(old: Concert, new: Concert) = old == new
}) {
    init { stateRestorationPolicy = StateRestorationPolicy.PREVENT_WHEN_EMPTY }
    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val poster: ImageView = view.findViewById(R.id.ivSavedPoster)
        val title: TextView = view.findViewById(R.id.tvSavedTitle)
        val date: TextView = view.findViewById(R.id.tvSavedDate)
        val price: TextView = view.findViewById(R.id.tvSavedPrice)
        val remove: View = view.findViewById(R.id.btnRemoveSaved)
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_saved_concert, parent, false))
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val concert = getItem(position)
        holder.poster.setImageResource(ConcertRepository.posterResId(concert.image))
        holder.title.text = concert.title
        holder.date.text = "${ConcertRepository.formatDate(concert.date)} · ${concert.city}"
        holder.price.text = if (concert.stock <= 0) "Sold out" else ConcertRepository.formatRupiah(concert.price)
        holder.remove.contentDescription = "Remove ${concert.artist} from saved concerts"
        holder.remove.setOnClickListener { remove(concert) }
        holder.itemView.setOnClickListener { open(concert) }
    }
    fun updateData(items: List<Concert>, onCommitted: (() -> Unit)? = null) {
        submitList(items) { onCommitted?.invoke() }
    }
}
