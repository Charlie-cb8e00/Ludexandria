package com.ludexandria.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public class RecomendacionRequest {
    @Min(5)
    @Max(600)
    private int tiempo = 60;
    @Size(max = 80)
    private String plataforma = "";
    @Size(max = 120)
    private String animo = "";

    public int getTiempo() { return tiempo; }
    public void setTiempo(int tiempo) { this.tiempo = tiempo; }
    public String getPlataforma() { return plataforma; }
    public void setPlataforma(String plataforma) { this.plataforma = plataforma; }
    public String getAnimo() { return animo; }
    public void setAnimo(String animo) { this.animo = animo; }
}
