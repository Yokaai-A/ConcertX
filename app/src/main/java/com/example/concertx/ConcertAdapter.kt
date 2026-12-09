package com.example.concertx

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class ConcertAdapter(
    private var items: List<Concert>,
    private val onItemClick: (Concert) -> Unit,
    private val onFavoriteClick: ((Concert) -> Unit)? = null
) : RecyclerView.Adapter<ConcertAdapter.ConcertViewHolder>() {

    class ConcertViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivPoster: ImageView = view.findViewById(R.id.ivPoster)
        val ivFavorite: ImageView = view.findViewById(R.id.ivFavorite)
        val tvArtist: TextView = view.findViewById(R.id.tvArtist)
        val tvStockBadge: TextView = view.findViewById(R.id.tvStockBadge)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvVenue: TextView = view.findViewById(R.id.tvVenue)
        val tvCity: TextView = view.findViewById(R.id.tvCity)
        val tvDate: TextView = view.findViewById(R.id.tvDate)
        val tvPrice: TextView = view.findViewById(R.id.tvPrice)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConcertViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_concert, parent, false)
        return ConcertViewHolder(view)
    }

    override fun onBindViewHolder(holder: ConcertViewHolder, position: Int) {
        val concert = items[position]
        val ctx = holder.itemView.context
        val userId = SessionManager.userId(ctx)

        holder.ivPoster.setImageResource(ConcertRepository.posterResId(concert.image))
        holder.tvArtist.text = concert.artist.uppercase()
        holder.tvTitle.text = concert.title
        holder.tvVenue.text = concert.venue
        holder.tvCity.text = concert.city
        holder.tvDate.text = ConcertRepository.formatDate(concert.date)
        holder.tvPrice.text = ConcertRepository.formatRupiah(concert.price)

        val isSaved = ConcertRepository.isSaved(userId, concert.concertId)
        holder.ivPoster.contentDescription = "${concert.artist} concert poster"
        holder.ivFavorite.contentDescription =
            if (isSaved) "Remove ${concert.artist} from saved concerts" else "Save ${concert.artist} concert"
        holder.ivFavorite.setImageResource(
            if (isSaved) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
        )
        holder.ivFavorite.setColorFilter(
            ContextCompat.getColor(ctx, if (isSaved) R.color.cx_danger else R.color.cx_text_secondary)
        )
        holder.ivFavorite.setOnClickListener {
            holder.ivFavorite.pulseFeedback()
            if (onFavoriteClick != null) {
                onFavoriteClick.invoke(concert)
            } else {
                ConcertRepository.toggleSaved(userId, concert.concertId)
                val position = holder.bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) notifyItemChanged(position)
            }
        }

        when {
            concert.stock <= 0 -> {
                holder.tvStockBadge.text = "Sold Out"
                holder.tvStockBadge.setBackgroundResource(R.drawable.bg_chip_danger)
                holder.tvStockBadge.setTextColor(ContextCompat.getColor(ctx, R.color.cx_danger))
            }
            concert.stock <= 20 -> {
                holder.tvStockBadge.text = "Only ${concert.stock} left"
                holder.tvStockBadge.setBackgroundResource(R.drawable.bg_chip_amber)
                holder.tvStockBadge.setTextColor(ContextCompat.getColor(ctx, R.color.cx_ink))
            }
            else -> {
                holder.tvStockBadge.text = "${concert.stock} left"
                holder.tvStockBadge.background = null
                holder.tvStockBadge.setTextColor(ContextCompat.getColor(ctx, R.color.cx_text_secondary))
            }
        }

        holder.itemView.setOnClickListener { onItemClick(concert) }
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<Concert>) {
        items = newItems
        notifyDataSetChanged()
    }
}
