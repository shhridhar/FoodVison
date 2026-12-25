package com.example.foodvison.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.designsystem.AvatarStack;
import com.example.foodvison.designsystem.SoftCard;
import com.example.foodvison.models.HomeMealCard;
import com.example.foodvison.utils.AnimHelper;

import java.util.List;
import java.util.Locale;

/**
 * HomeMealAdapter.java — horizontal carousel adapter for Breakfast,
 * Lunch, Dinner, and Snacks SoftCards on the Home screen.
 *
 * Plays a staggered slide-and-fade entrance animation when bound.
 */
public class HomeMealAdapter
        extends RecyclerView.Adapter<HomeMealAdapter.CardViewHolder> {

    public interface OnCardClickListener {
        void onCardClick(HomeMealCard card);
    }

    private final List<HomeMealCard>  cards;
    private final OnCardClickListener listener;
    private boolean animateEntrance = true;

    public HomeMealAdapter(List<HomeMealCard> cards, OnCardClickListener listener) {
        this.cards    = cards;
        this.listener = listener;
    }

    /** Call before notifyDataSetChanged() when refreshing to replay stagger. */
    public void triggerEntranceAnimation() {
        animateEntrance = true;
    }

    @NonNull
    @Override
    public CardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_home_meal_card, parent, false);
        return new CardViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CardViewHolder holder, int position) {
        final HomeMealCard card = cards.get(position);

        holder.softCard.setAccentBarColor(card.accentColor);
        holder.tvSlot.setText(card.title);
        holder.tvKcal.setText(String.format(Locale.getDefault(),
                "%,d kcal", card.calories));

        String countLabel = card.itemCount == 1
                ? "1 item"
                : card.itemCount + " items";
        holder.tvCount.setText(countLabel);
        holder.tvTime.setText(card.timeLabel);

        // Show at least 1 muted dot or up to 4 overlapping thumbnails
        holder.avatarStack.setVisibility(card.itemCount > 0 ? View.VISIBLE : View.INVISIBLE);
        holder.avatarStack.setCount(Math.min(card.itemCount, 4));

        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onCardClick(card);
                }
            }
        });

        holder.softCard.setOnMenuClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onCardClick(card);
                }
            }
        });

        // Staggered slide + fade entrance animation (respects system setting)
        if (animateEntrance && AnimHelper.areAnimationsEnabled(holder.itemView.getContext())) {
            holder.itemView.setAlpha(0f);
            holder.itemView.setTranslationX(36f);
            holder.itemView.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setStartDelay(position * 75L)
                    .setDuration(320L)
                    .start();
            if (position == getItemCount() - 1) {
                animateEntrance = false;
            }
        } else {
            holder.itemView.setAlpha(1f);
            holder.itemView.setTranslationX(0f);
        }
    }

    @Override
    public int getItemCount() {
        return cards.size();
    }

    static class CardViewHolder extends RecyclerView.ViewHolder {
        SoftCard    softCard;
        TextView    tvSlot, tvKcal, tvCount, tvTime;
        AvatarStack avatarStack;

        CardViewHolder(@NonNull View itemView) {
            super(itemView);
            softCard    = (SoftCard) itemView;
            tvSlot      = itemView.findViewById(R.id.tv_meal_slot);
            tvKcal      = itemView.findViewById(R.id.tv_meal_kcal);
            tvCount     = itemView.findViewById(R.id.tv_meal_items_count);
            tvTime      = itemView.findViewById(R.id.tv_meal_time);
            avatarStack = itemView.findViewById(R.id.avatar_stack);
        }
    }
}
