package com.krikbuzz.core;

import java.util.List;

/** Fictional teams, so simulated stats are never attributed to real people. */
public final class Teams {
    public static final String HOME = "Mumbai Mariners";
    public static final String AWAY = "Chennai Comets";

    private static final List<String> HOME_XI = List.of("Arjun Rao", "Kabir Shah", "Vivaan Iyer", "Rohan Das",
            "Ishaan Nair", "Dev Malhotra", "Aditya Sen", "Nikhil Bose", "Farhan Ali", "Yash Kulkarni", "Manav Gill");
    private static final List<String> AWAY_XI = List.of("Karthik Menon", "Sameer Khan", "Pranav Reddy", "Aryan Joshi",
            "Tanmay Ghosh", "Harsh Vyas", "Imran Sheikh", "Varun Pillai", "Siddharth Jain", "Zaid Mirza", "Om Prakash");

    private Teams() {}

    public static List<String> players(String team) { return HOME.equals(team) ? HOME_XI : AWAY_XI; }

    public static String other(String team) { return HOME.equals(team) ? AWAY : HOME; }

    public static List<String> allPlayers() {
        return java.util.stream.Stream.concat(HOME_XI.stream(), AWAY_XI.stream()).toList();
    }
}
