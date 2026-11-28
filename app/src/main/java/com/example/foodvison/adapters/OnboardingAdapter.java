package com.example.foodvison.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;

/**
 * OnboardingAdapter — ViewPager2 adapter for onboarding pages.
 *
 * Each page shows an abstract illustration, a headline, and
 * one line of body text inside item_onboarding_page.xml.
 */
public class OnboardingAdapter
        extends RecyclerView.Adapter<OnboardingAdapter.PageViewHolder> {

    /** Drawable resource IDs for each page's illustration */
    private final int[] illustrations;

    /** Headline text for each page */
    private final String[] headlines;

    /** Body text for each page */
    private final String[] bodies;

    /**
     * @param illustrations drawable res IDs for the illustrations
     * @param headlines     headline strings
     * @param bodies        body-text strings
     */
    public OnboardingAdapter(int[] illustrations,
                             String[] headlines,
                             String[] bodies) {
        this.illustrations = illustrations;
        this.headlines     = headlines;
        this.bodies        = bodies;
    }

    @NonNull
    @Override
    public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent,
                                             int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_onboarding_page, parent, false);
        return new PageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PageViewHolder holder,
                                 int position) {
        // Set the illustration drawable
        holder.ivIllustration.setImageResource(
                illustrations[position]);

        // Set headline and body
        holder.tvHeadline.setText(headlines[position]);
        holder.tvBody.setText(bodies[position]);
    }

    @Override
    public int getItemCount() {
        return illustrations.length;
    }

    /**
     * ViewHolder for a single onboarding page.
     */
    static class PageViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivIllustration;
        final TextView  tvHeadline;
        final TextView  tvBody;

        PageViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIllustration = itemView.findViewById(R.id.iv_illustration);
            tvHeadline     = itemView.findViewById(R.id.tv_headline);
            tvBody         = itemView.findViewById(R.id.tv_body);
        }
    }
}
