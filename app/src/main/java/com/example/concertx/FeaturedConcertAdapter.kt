package com.example.concertx

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.graphics.Matrix
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.core.view.doOnLayout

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
        val widthDp = parent.resources.configuration.screenWidthDp
        view.layoutParams.width = ((widthDp - 52).coerceIn(240, 360) * parent.resources.displayMetrics.density).toInt()
        return FeaturedViewHolder(view)
    }

    override fun onBindViewHolder(holder: FeaturedViewHolder, position: Int) {
        val concert = items[position]
        holder.ivPoster.setImageResource(ConcertRepository.posterResId(concert.image))
        holder.ivPoster.tag = concert.image
        holder.ivPoster.scaleType = ImageView.ScaleType.CENTER_CROP
        holder.ivPoster.doOnLayout { poster ->
            // Keep the artist's face in the upper part of the wide spotlight crop.
            if (poster.tag == "niki" || poster.tag == "tulus") {
                val image = poster as ImageView
                val drawable = image.drawable ?: return@doOnLayout
                val scale = maxOf(
                    image.width.toFloat() / drawable.intrinsicWidth,
                    image.height.toFloat() / drawable.intrinsicHeight
                )
                image.scaleType = ImageView.ScaleType.MATRIX
                image.imageMatrix = Matrix().apply {
                    setScale(scale, scale)
                    val verticalBias = if (poster.tag == "tulus") 0.3f else 0f
                    postTranslate(
                        (image.width - drawable.intrinsicWidth * scale) / 2f,
                        (image.height - drawable.intrinsicHeight * scale) * verticalBias
                    )
                }
            }
        }
        holder.tvCity.text = concert.city
        holder.ivPoster.contentDescription = "${concert.artist} concert artwork"
        holder.tvArtist.text = concert.artist.uppercase()
        holder.tvTitle.text = concert.title.substringAfter(": ", concert.title)
        holder.tvMeta.text = "${ConcertRepository.formatDate(concert.date)} / ${concert.venue}"
        holder.tvPrice.text = "From ${ConcertRepository.formatRupiah(concert.price)}"
        holder.itemView.setOnClickListener { onItemClick(concert) }
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<Concert>) {
        items = newItems
        notifyDataSetChanged()
    }
}
