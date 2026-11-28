package com.grandvista.room.dto;

import com.grandvista.room.entity.RoomType;

import java.math.BigDecimal;

public class RoomDto {

    private Long id;
    private String hotelName;
    private String roomNumber;
    private RoomType roomType;
    private Integer capacity;
    private BigDecimal basePrice;
    private BigDecimal currentPrice;
    private Boolean active;

    public RoomDto() {
    }

    public RoomDto(Long id, String hotelName, String roomNumber, RoomType roomType, Integer capacity, BigDecimal basePrice, BigDecimal currentPrice, Boolean active) {
        this.id = id;
        this.hotelName = hotelName;
        this.roomNumber = roomNumber;
        this.roomType = roomType;
        this.capacity = capacity;
        this.basePrice = basePrice;
        this.currentPrice = currentPrice;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getHotelName() {
        return hotelName;
    }

    public void setHotelName(String hotelName) {
        this.hotelName = hotelName;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public void setRoomNumber(String roomNumber) {
        this.roomNumber = roomNumber;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public void setRoomType(RoomType roomType) {
        this.roomType = roomType;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(BigDecimal basePrice) {
        this.basePrice = basePrice;
    }

    public BigDecimal getCurrentPrice() {
        return currentPrice;
    }

    public void setCurrentPrice(BigDecimal currentPrice) {
        this.currentPrice = currentPrice;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}

