package com.neongobblers.game;

import android.os.Parcel;
import android.os.Parcelable;

public class Piece implements Parcelable {

    public enum PieceSize {
        SMALL(18f),
        MEDIUM(28f),
        LARGE(40f);

        private final float radiusDp;

        PieceSize(float radiusDp) {
            this.radiusDp = radiusDp;
        }

        public float getRadiusDp() {
            return radiusDp;
        }
    }

    public enum PieceColor {
        RED,
        BLUE
    }

    private PieceSize size;
    private PieceColor color;
    private boolean isSelected;

    public Piece(PieceSize size, PieceColor color) {
        this.size = size;
        this.color = color;
        this.isSelected = false;
    }

    protected Piece(Parcel in) {
        size = PieceSize.valueOf(in.readString());
        color = PieceColor.valueOf(in.readString());
        isSelected = in.readByte() != 0;
    }

    public static final Creator<Piece> CREATOR = new Creator<Piece>() {
        @Override
        public Piece createFromParcel(Parcel in) {
            return new Piece(in);
        }

        @Override
        public Piece[] newArray(int size) {
            return new Piece[size];
        }
    };

    public boolean canGobble(Piece other) {
        if (other == null) return true;
        return this.getOrdinalSize() > other.getOrdinalSize();
    }

    public float getRadiusDp() {
        return size.getRadiusDp();
    }

    public int getOrdinalSize() {
        return size.ordinal();
    }

    public PieceSize getSize() {
        return size;
    }

    public PieceColor getColor() {
        return color;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public void setSelected(boolean selected) {
        isSelected = selected;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(size.name());
        dest.writeString(color.name());
        dest.writeByte((byte) (isSelected ? 1 : 0));
    }

    @Override
    public String toString() {
        return "Piece{" +
                "color=" + color +
                ", size=" + size +
                ", isSelected=" + isSelected +
                '}';
    }
}
