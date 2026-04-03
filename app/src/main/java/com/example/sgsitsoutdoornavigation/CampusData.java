package com.example.sgsitsoutdoornavigation;

import com.google.android.gms.maps.model.LatLng;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CampusData {

    private static final Map<String, LatLng> sgsitsLocations = new HashMap<>() ;

    static {
        // Suhani, add all your SGSITS points here
        sgsitsLocations.put("Library", new LatLng(22.7258, 75.8720));
        sgsitsLocations.put("ATC Building", new LatLng(22.7245, 75.8715));
        sgsitsLocations.put("Computer Dept", new LatLng(22.7262, 75.8725));
        sgsitsLocations.put("Main Gate", new LatLng(22.7240, 75.8705));
        sgsitsLocations.put("Workshop", new LatLng(22.7250, 75.8730));
    }

    public static LatLng getCoords(String name) {
        return sgsitsLocations.get(name) ;
    }

    // this method gives shrishty a list of names of all the avaialale destination coordinates .

    public static List<String> getAllNames(){

        List<String> result = new ArrayList<>() ;

        for(String name : sgsitsLocations.keySet()) {

            result.add(name) ;

        }

        return result ;

    }
}
