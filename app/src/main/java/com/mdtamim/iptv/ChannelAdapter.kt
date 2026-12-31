package com.mdtamim.iptv

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ChannelAdapter(private val onClick: (Channel) -> Unit) : RecyclerView.Adapter<ChannelAdapter.VH>() {
    private var list: List<Channel> = emptyList()
    fun submitList(newList: List<Channel>) { list = newList; notifyDataSetChanged() }
    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.channelTitle)
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_channel, parent, false))
    }
    override fun onBindViewHolder(holder: VH, position: Int) {
        val ch = list[position]
        holder.title.text = ch.name
        holder.itemView.setOnClickListener { onClick(ch) }
    }
    override fun getItemCount(): Int = list.size
}
