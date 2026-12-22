package com.layarid.tv

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load

class ChannelAdapter(
    private var items: List<Channel>,
    private var favorites: Set<String>,
    private val onClick: (Channel) -> Unit,
    private val onToggleFav: (Channel) -> Unit,
    private val onDelete: (Channel) -> Unit
) : RecyclerView.Adapter<ChannelAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val logoWrap: View = view.findViewById(R.id.logoWrap)
        val ivLogo: ImageView = view.findViewById(R.id.ivLogo)
        val tvMonogram: TextView = view.findViewById(R.id.tvMonogram)
        val tvName: TextView = view.findViewById(R.id.tvName)
        val tvMeta: TextView = view.findViewById(R.id.tvMeta)
        val btnFav: ImageButton = view.findViewById(R.id.btnFav)
        val btnDelete: ImageButton = view.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_channel, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val ch = items[position]
        holder.tvName.text = ch.name
        val serverTxt = if (ch.sources.size > 1) "${ch.sources.size} server" else "1 server"
        holder.tvMeta.text = "${ch.group} · $serverTxt"

        val bg = GradientDrawable().apply {
            cornerRadius = 20f
            setColor(try { Color.parseColor(ch.colorHex) } catch (_: Exception) { Color.parseColor("#1E3A5F") })
        }
        holder.logoWrap.background = bg

        if (!ch.logo.isNullOrBlank()) {
            holder.tvMonogram.visibility = View.GONE
            holder.ivLogo.visibility = View.VISIBLE
            holder.ivLogo.load(ch.logo) {
                crossfade(true)
                listener(onError = { _, _ ->
                    holder.ivLogo.visibility = View.GONE
                    holder.tvMonogram.visibility = View.VISIBLE
                    holder.tvMonogram.text = ch.monogram()
                })
            }
        } else {
            holder.ivLogo.visibility = View.GONE
            holder.tvMonogram.visibility = View.VISIBLE
            holder.tvMonogram.text = ch.monogram()
        }

        val isFav = favorites.contains(ch.id)
        holder.btnFav.setImageResource(
            if (isFav) android.R.drawable.btn_star_big_on else android.R.drawable.btn_star_big_off
        )

        holder.itemView.setOnClickListener { onClick(ch) }
        holder.itemView.setOnLongClickListener {
            onDelete(ch)
            true
        }
        holder.btnFav.setOnClickListener { onToggleFav(ch) }
        holder.btnDelete.setOnClickListener { onDelete(ch) }
    }

    override fun getItemCount(): Int = items.size

    fun submit(newItems: List<Channel>, newFavorites: Set<String>) {
        items = newItems
        favorites = newFavorites
        notifyDataSetChanged()
    }
}
