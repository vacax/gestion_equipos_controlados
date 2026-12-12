package edu.pucmm.eict.gec.support;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Reloj controlable para pruebas. */
public class MutableClock extends Clock {

    private final ZoneId zona;
    private Instant instante;

    public MutableClock(LocalDateTime inicio, ZoneId zona) {
        this.zona = zona;
        fijar(inicio);
    }

    public void fijar(LocalDateTime fechaHora) {
        this.instante = fechaHora.atZone(zona).toInstant();
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        MutableClock otro = new MutableClock(LocalDateTime.now(), zone);
        otro.instante = this.instante;
        return otro;
    }

    @Override
    public Instant instant() {
        return instante;
    }
}
