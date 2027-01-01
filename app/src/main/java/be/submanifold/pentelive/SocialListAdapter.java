package be.submanifold.pentelive;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;

import androidx.core.content.ContextCompat;

import android.text.SpannableStringBuilder;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseExpandableListAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import be.submanifold.pentelive.liveGameRoom.LivePlayer;

/**
 * Created by waliedothman on 02/02/2017.
 */

public class SocialListAdapter extends BaseExpandableListAdapter {


    List<LivePlayer> playersArray;

    private LayoutInflater inflater;

    private boolean following = false;

    private int game = 51;

    public void setGame(int game) {
        this.game = game;
    }

    public void setFollowing(boolean following) {
        this.following = following;
    }

    private final Context ctx;

    public SocialListAdapter() {
        this.playersArray = new ArrayList<>();
        ctx = MyApplication.getContext();
    }

    public void setInflater(LayoutInflater inflater) {
        this.inflater = inflater;
    }

    public void setPlayersArray(List<LivePlayer> playersArray) {
        this.playersArray = playersArray;
    }

    public List<LivePlayer> getPlayersArray() {
        return playersArray;
    }


    @Override
    public int getGroupCount() {
        return 1;
    }

    @Override
    public int getChildrenCount(int groupPosition) {
        return playersArray.size();
    }

    @Override
    public Object getGroup(int groupPosition) {
        return null;
    }

    @Override
    public Object getChild(int groupPosition, int childPosition) {
        return null;
    }

    @Override
    public long getGroupId(int groupPosition) {
        return groupPosition;
    }

    @Override
    public long getChildId(int groupPosition, int childPosition) {
        return childPosition;
    }

    @Override
    public boolean hasStableIds() {
        return false;
    }


    // Null root kept: with the list as root, dashboardgroup_layout's fixed 30dp height and empty's 0dp width would
    // replace the list's default match_parent x wrap_content.
    @SuppressLint("InflateParams")
    @Override
    public View getGroupView(int groupPosition, boolean isExpanded, View convertView, ViewGroup parent) {
        if (following) {
            if (convertView == null) {
                convertView = inflater.inflate(R.layout.dashboardgroup_layout, null);
            }
            convertView.setBackgroundColor(ContextCompat.getColor(ctx, R.color.britishracinggreen));
            String title = ctx.getString(R.string.hold_to_unfollow);
            ((TextView) convertView.findViewById(R.id.textView)).setText(title);
        } else {
            if (convertView == null) {
                convertView = inflater.inflate(R.layout.empty, null);
            }
        }
        return convertView;
    }

    // Null root kept: with the list as root, social_row's ?android:attr/listPreferredItemHeight height would replace
    // the list's default wrap_content height.
    @SuppressLint("InflateParams")
    @Override
    public View getChildView(int groupPosition, int childPosition, boolean isLastChild, View convertView, ViewGroup parent) {

        if (convertView == null) {
            convertView = inflater.inflate(R.layout.social_row, null);
        }
        LivePlayer player = playersArray.get(childPosition);
        TextView nameTextView = convertView.findViewById(R.id.nameText);
        TextView ratingTextView = convertView.findViewById(R.id.ratingText);
        convertView.setBackground(null);
        int primaryColor = Helpers.getResourceColor(ctx, R.color.colorPrimary);
        nameTextView.setTextColor(primaryColor);
        ratingTextView.setTextColor(primaryColor);

        nameTextView.setText("");
        ratingTextView.setText("");

        ImageView imgVw = convertView.findViewById(R.id.imageView);
        imgVw.setVisibility(View.VISIBLE);
        imgVw.setAlpha(1f);
        Bitmap avatar = null;
        avatar = PentePlayer.avatars.get(player.getName());
        if (avatar != null) {
            imgVw.setImageBitmap(avatar);
        } else if (PentePlayer.loadAvatars) {
            imgVw.setAlpha(0.05f);
            imgVw.setImageResource(R.drawable.ic_action_android);
        } else {
            imgVw.setVisibility(View.GONE);
        }
        SpannableStringBuilder sb = player.coloredNameString(nameTextView.getLineHeight());
        PentePlayer.markIfOnline(player.getName(), sb);
        NameEffects.setText(parent, nameTextView, sb, player.getName().length(), player.getNameEffect(), player.getName());

        int rating = player.getRating(game);
        ((TextView) convertView.findViewById(R.id.ratingText)).setText(String.valueOf(rating));
        ((TextView) convertView.findViewById(R.id.ratingColorText)).setText(player.coloredRatingSquare(rating));

        return convertView;
    }

    @Override
    public boolean isChildSelectable(int groupPosition, int childPosition) {
        return true;
    }


    @Override
    public void onGroupCollapsed(int groupPosition) {
        super.onGroupCollapsed(groupPosition);
    }

    @Override
    public void onGroupExpanded(int groupPosition) {
        super.onGroupExpanded(groupPosition);
    }

    public void updateList() {
        notifyDataSetChanged();
    }
}
