package com.example.concertx

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class FeaturedConcertAdapter(
    private var items: List<Concert>,
    private val onItemClick: (Concert) -> Unit
) : RecyclerView.Adapter<FeaturedConcertAdapter.FeaturedViewHolder>() {

    class FeaturedViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivPoster: ImageView = view.findViewById(R.id.ivFeaturedPoster)
        val tvCity: TextView = view.findViewById(R.id.tvFeaturedCity)
        val tvArtist: TextView = view.findViewById(R.id.tvFeaturedArtist)
        val tvTitle: TextView = view.findViewById(R.id.tvFeaturedTitle)
        val tvMeta: TextView = view.findViewById(R.id.tvFeaturedMeta)
        val tvPrice: TextView = view.findViewById(R.id.tvFeaturedPrice)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FeaturedViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_featured_concert, parent, false)
        return FeaturedViewHolder(view)
    }

    override fun onBindViewHolder(holder: FeaturedViewHolder, position: Int) {
        val concert = items[position]
        holder.ivPoster.setImageResource(ConcertRepository.posterResId(concert.image))
        holder.tvCity.text = concert.city
        holder.tvArtist.text = concert.artist
        holder.tvTitle.text = concert.title
        holder.tvMeta.text = "${concert.venue} • ${concert.date}"
        holder.tvPrice.text = "${ConcertRepository.formatRupiah(concert.price)} →"
        holder.itemView.setOnClickListener { onItemClick(concert) }
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<Concert>) {
        items = newItems
        notifyDataSetChanged()
    }
}
