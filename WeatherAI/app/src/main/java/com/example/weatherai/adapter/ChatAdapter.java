package com.example.weatherai.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.weatherai.R;
import com.example.weatherai.entity.Message;

import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 聊天消息列表适配器
 * 区分用户消息（靠右）和AI回复（靠左）
 */
public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ViewHolder> {

    private List<Message> messages;

    public ChatAdapter(List<Message> messages) {
        this.messages = messages;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Message msg = messages.get(position);

        // 格式化时间
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        holder.timeText.setText(sdf.format(new Date(msg.getTimestamp())));

        // 同时设置用户和AI内容（根据type显示/隐藏对应的布局）
        holder.userContent.setText(msg.getContent());
        holder.aiContent.setText(msg.getContent());

        if (msg.getType() == Message.TYPE_USER) {
            // 用户消息：靠右，蓝色背景
            holder.userLayout.setVisibility(View.VISIBLE);
            holder.aiLayout.setVisibility(View.GONE);
        } else {
            // AI消息：靠左，灰色背景
            holder.userLayout.setVisibility(View.GONE);
            holder.aiLayout.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    /**
     * 在末尾添加一条消息并刷新
     */
    public void addMessage(Message msg) {
        messages.add(msg);
        notifyItemInserted(messages.size() - 1);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        LinearLayout userLayout, aiLayout;
        TextView userContent, aiContent, timeText;

        ViewHolder(View itemView) {
            super(itemView);
            userLayout = itemView.findViewById(R.id.layout_user_msg);
            aiLayout = itemView.findViewById(R.id.layout_ai_msg);
            userContent = itemView.findViewById(R.id.tv_user_content);
            aiContent = itemView.findViewById(R.id.tv_ai_content);
            timeText = itemView.findViewById(R.id.tv_chat_time);
        }
    }
}
