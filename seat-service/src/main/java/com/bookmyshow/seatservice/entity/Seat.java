package com.bookmyshow.seatservice.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "seats" ,
     uniqueConstraints = @UniqueConstraint(
             columnNames = {"show_id", "seat_number"}
     )
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long showId;
    private String seatNumber;

    @Enumerated(EnumType.STRING)
    private SeatStatus status;

    private Long bookedBy;

    @Version
    private Long version;
}
