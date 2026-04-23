package com.example.check_network_connection;

public final class Country {

    private final String name;
    private final String capital;
    private final String region;
    private final long population;

    public Country(String name, String capital, String region, long population) {
        this.name = name;
        this.capital = capital;
        this.region = region;
        this.population = population;
    }

    public String getName() {
        return name;
    }

    public String getCapital() {
        return capital;
    }

    public String getRegion() {
        return region;
    }

    public long getPopulation() {
        return population;
    }
}
