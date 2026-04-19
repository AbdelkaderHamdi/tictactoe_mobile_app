package com.neongobblers;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;
import androidx.recyclerview.widget.RecyclerView;

public class HowToPlayActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private LinearLayout dotsContainer;
    private TextView btnSkip, btnNext;
    private ImageView btnBack;

    private String[] titles = {
            "Each player has 6 pieces",
            "Fill the 3×3 grid",
            "Big beats small!",
            "Connect 3 to Win"
    };

    private String[] subtitles = {
            "Small × 3 · Medium × 2 · Large × 1",
            "Get 3 in a row to win",
            "Cover smaller pieces with larger ones",
            "Line up 3 visible pieces of your color"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_how_to_play);

        viewPager = findViewById(R.id.view_pager);
        dotsContainer = findViewById(R.id.dots_container);
        btnSkip = findViewById(R.id.btn_skip);
        btnNext = findViewById(R.id.btn_next);
        btnBack = findViewById(R.id.btn_back);

        btnBack.setOnClickListener(v -> finish());
        btnSkip.setOnClickListener(v -> finish());
        btnNext.setOnClickListener(v -> {
            if (viewPager.getCurrentItem() < titles.length - 1) {
                viewPager.setCurrentItem(viewPager.getCurrentItem() + 1);
            } else {
                finish();
            }
        });

        TutorialAdapter adapter = new TutorialAdapter();
        viewPager.setAdapter(adapter);

        setupDots(titles.length);
        updateDots(0);

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                updateDots(position);
                
                if (position == titles.length - 1) {
                    btnNext.setText("Got it");
                } else {
                    btnNext.setText("Next");
                }
            }
        });
    }

    private void setupDots(int count) {
        dotsContainer.removeAllViews();
        for (int i = 0; i < count; i++) {
            ImageView dot = new ImageView(this);
            dot.setImageDrawable(getResources().getDrawable(android.R.drawable.presence_invisible));
            
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            params.setMargins(8, 0, 8, 0);
            
            // Generate a simple dot
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            gd.setSize(24, 24);
            gd.setColor(Color.parseColor("#443366")); // Inactive
            dot.setImageDrawable(gd);
            
            dotsContainer.addView(dot, params);
        }
    }

    private void updateDots(int position) {
        for (int i = 0; i < dotsContainer.getChildCount(); i++) {
            ImageView dot = (ImageView) dotsContainer.getChildAt(i);
            android.graphics.drawable.GradientDrawable gd = (android.graphics.drawable.GradientDrawable) dot.getDrawable();
            if (i == position) {
                gd.setColor(Color.parseColor("#a78bfa")); // Active
            } else {
                gd.setColor(Color.parseColor("#443366")); // Inactive
            }
        }
    }

    private class TutorialAdapter extends RecyclerView.Adapter<TutorialAdapter.ViewHolder> {

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_tutorial_page, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            holder.title.setText(titles[position]);
            holder.subtitle.setText(subtitles[position]);
            holder.animView.setSlideAndStart(position);
        }

        @Override
        public int getItemCount() {
            return titles.length;
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView title, subtitle;
            TutorialAnimView animView;

            ViewHolder(View itemView) {
                super(itemView);
                title = itemView.findViewById(R.id.tutorial_title);
                subtitle = itemView.findViewById(R.id.tutorial_subtitle);
                animView = itemView.findViewById(R.id.tutorial_anim_view);
            }
        }
    }
}
