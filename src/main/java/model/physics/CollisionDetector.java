package model.physics;

import model.networks.Port;
import model.networks.Wire;
import model.packets.Packet;
import model.packets.PacketState;

import java.awt.Point;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class CollisionDetector {
    
    // Spatial hashing parameters for broad-phase culling
    private static final int GRID_CELL_SIZE = 50; // Adjust based on typical packet size
    private static final Map<String, List<Packet>> spatialGrid = new HashMap<>();

    public static List<List<Packet>> detectCollisions(List<Packet> packets) {
        List<List<Packet>> collidingPairs = new ArrayList<>();
        List<List<Packet>> potentialCollisions = broadPhaseDetectionOptimized(packets);

        for (List<Packet> pair : potentialCollisions) {
            if (narrowPhaseDetection(pair.get(0), pair.get(1))) {
                collidingPairs.add(pair);
            }
        }
        return collidingPairs;
    }
    
    /**
     * Optimized broad-phase detection using spatial hashing to reduce O(n²) to near O(n)
     */
    public static List<List<Packet>> broadPhaseDetectionOptimized(List<Packet> packets) {
        if (packets == null || packets.size() < 2) {
            return new ArrayList<>();
        }
        
        // Clear and rebuild spatial grid
        spatialGrid.clear();
        
        // Phase 1: Populate spatial grid
        for (Packet packet : packets) {
            if (packet == null || packet.getPosition() == null) {
                continue;
            }
            
            // Calculate grid cells this packet occupies (considering its radius)
            int minX = (int) ((packet.getPosition().getX() - packet.getRadius()) / GRID_CELL_SIZE);
            int maxX = (int) ((packet.getPosition().getX() + packet.getRadius()) / GRID_CELL_SIZE);
            int minY = (int) ((packet.getPosition().getY() - packet.getRadius()) / GRID_CELL_SIZE);
            int maxY = (int) ((packet.getPosition().getY() + packet.getRadius()) / GRID_CELL_SIZE);
            
            // Add packet to all cells it occupies
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    String cellKey = x + "," + y;
                    spatialGrid.computeIfAbsent(cellKey, k -> new ArrayList<>()).add(packet);
                }
            }
        }
        
        // Phase 2: Check collisions only within same grid cells
        List<List<Packet>> potentialPairs = new ArrayList<>();
        
        for (List<Packet> cellPackets : spatialGrid.values()) {
            // Only check pairs within the same cell
            for (int i = 0; i < cellPackets.size(); i++) {
                for (int j = i + 1; j < cellPackets.size(); j++) {
                    Packet p1 = cellPackets.get(i);
                    Packet p2 = cellPackets.get(j);
                    
                    // Enhanced null checks
                    if (p1 == null || p2 == null || p1.getPosition() == null || p2.getPosition() == null) {
                        continue;
                    }
                    
                    // Quick distance check (more precise than grid-based check)
                    double distanceSquared = Math.pow(p1.getPosition().getX() - p2.getPosition().getX(), 2) +
                            Math.pow(p1.getPosition().getY() - p2.getPosition().getY(), 2);
                    // Use physical radius for collision detection (already scaled)
                    double sumRadiiSquared = Math.pow(p1.getRadius() + p2.getRadius(), 2);

                    if (distanceSquared <= sumRadiiSquared) {
                        // Use a more efficient duplicate detection using packet IDs
                        String pairKey = createPairKey(p1, p2);
                        boolean alreadyAdded = false;
                        
                        // Quick check using a set-like approach
                        for (List<Packet> existingPair : potentialPairs) {
                            String existingKey = createPairKey(existingPair.get(0), existingPair.get(1));
                            if (pairKey.equals(existingKey)) {
                                alreadyAdded = true;
                                break;
                            }
                        }
                        
                        if (!alreadyAdded) {
                            List<Packet> pair = new ArrayList<>();
                            pair.add(p1);
                            pair.add(p2);
                            potentialPairs.add(pair);
                        }
                    }
                }
            }
        }
        
        return potentialPairs;
    }
    
    /**
     * Creates a consistent key for packet pairs to avoid duplicates
     */
    private static String createPairKey(Packet p1, Packet p2) {
        if (p1 == null || p2 == null) {
            return "";
        }
        // Ensure consistent ordering regardless of parameter order
        String id1 = p1.getId();
        String id2 = p2.getId();
        return id1.compareTo(id2) < 0 ? id1 + ":" + id2 : id2 + ":" + id1;
    }
    
    /**
     * Cleanup method for spatial grid to prevent memory accumulation
     */
    public static void cleanupSpatialGrid() {
        spatialGrid.clear();
    }
    
    /**
     * Legacy broad-phase detection method (kept for compatibility/fallback)
     */
    public static List<List<Packet>> broadPhaseDetection(List<Packet> packets) {
        if (packets == null || packets.isEmpty()) {
            return new ArrayList<>();
        }
        
        List<List<Packet>> potentialPairs = new ArrayList<>();
        for (int i = 0; i < packets.size(); i++) {
            for (int j = i + 1; j < packets.size(); j++) {
                Packet p1 = packets.get(i);
                Packet p2 = packets.get(j);

                // Enhanced null checks
                if (p1 == null || p2 == null) {
                    continue;
                }
                
                if (p1.getPosition() == null || p2.getPosition() == null) {
                    continue;
                }

                double distanceSquared = Math.pow(p1.getPosition().getX() - p2.getPosition().getX(), 2) +
                        Math.pow(p1.getPosition().getY() - p2.getPosition().getY(), 2);
                // Use physical radius for collision detection (already scaled)
                double sumRadiiSquared = Math.pow(p1.getRadius() + p2.getRadius(), 2);

                if (distanceSquared <= sumRadiiSquared) {
                    List<Packet> pair = new ArrayList<>();
                    pair.add(p1);
                    pair.add(p2);
                    potentialPairs.add(pair);
                }
            }
        }
        return potentialPairs;
    }

    public static boolean narrowPhaseDetection(Packet p1, Packet p2) {
        if (p1 == null || p2 == null) {
            return false;
        }
        
        if (p1.getShape() == null || p2.getShape() == null || p1.getPosition() == null || p2.getPosition() == null) {
            return false;
        }

        List<Point2D.Double> vertices1 = p1.getVertices();
        List<Point2D.Double> vertices2 = p2.getVertices();
        
        // Check if vertices are valid
        if (vertices1 == null || vertices2 == null || vertices1.isEmpty() || vertices2.isEmpty()) {
            return false;
        }

        if (isSeparatingAxis(vertices1, vertices2)) {
            return false;
        }

        if (isSeparatingAxis(vertices2, vertices1)) {
            return false;
        }

        return true;
    }

    private static boolean isSeparatingAxis(List<Point2D.Double> vertsA, List<Point2D.Double> vertsB) {
        for (int i = 0; i < vertsA.size(); i++) {
            Point2D.Double p1 = vertsA.get(i);
            Point2D.Double p2 = vertsA.get((i + 1) % vertsA.size());

            Vector edge = new Vector(p2.getX() - p1.getX(), p2.getY() - p1.getY());
            Vector axis = new Vector(-edge.getY(), edge.getX());

            Projection projA = project(vertsA, axis);
            Projection projB = project(vertsB, axis);

            if (!projA.overlaps(projB)) {
                return true;
            }
        }
        return false;
    }

    private static Projection project(List<Point2D.Double> vertices, Vector axis) {
        double min = Double.MAX_VALUE;
        double max = Double.MIN_VALUE;

        for (Point2D.Double vertex : vertices) {
            double dotProduct = vertex.getX() * axis.getX() + vertex.getY() * axis.getY();
            min = Math.min(min, dotProduct);
            max = Math.max(max, dotProduct);
        }
        return new Projection(min, max);
    }

    private static class Projection {
        double min;
        double max;

        public Projection(double min, double max) {
            this.min = min;
            this.max = max;
        }

        public boolean overlaps(Projection other) {
            return this.max >= other.min && other.max >= this.min;
        }
    }

        public static boolean isPacketStillOnWire(Packet packet) {
        if (packet == null || packet.getCurrentWire() == null || packet.getState() != PacketState.ON_WIRE) {
            return false;
        }
        Wire wire = packet.getCurrentWire();
        Point2D.Double packetCenter = packet.getPosition();
        double packetRadius = packet.getRadius();

        if (packetCenter == null) return false;

        // Phase 2: Check distance to actual wire path (including bend points), not just straight line
        List<Point> pathPoints = wire.getPathPoints();
        if (pathPoints == null || pathPoints.size() < 2) return false;

        double minDistance = Double.MAX_VALUE;
        
        // Check distance to each segment of the wire path
        for (int i = 1; i < pathPoints.size(); i++) {
            Point p1 = pathPoints.get(i - 1);
            Point p2 = pathPoints.get(i);
            
            double segmentDistance = distanceToLineSegment(
                packetCenter.getX(), packetCenter.getY(), 
                p1.x, p1.y, p2.x, p2.y
            );
            
            minDistance = Math.min(minDistance, segmentDistance);
        }

        // Allow reasonable tolerance for curved wire movement
        double tolerance = packetRadius * 2.0; // More generous tolerance for curved paths
        return minDistance <= tolerance;
    }

    private static double distanceToLineSegment(double px, double py, double x1, double y1, double x2, double y2) {
        double l2 = (x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1);        if (l2 == 0.0) return Math.sqrt((px - x1) * (px - x1) + (py - y1) * (py - y1));
        double t = ((px - x1) * (x2 - x1) + (py - y1) * (y2 - y1)) / l2;

        t = Math.max(0, Math.min(1, t));

        double closestX = x1 + t * (x2 - x1);
        double closestY = y1 + t * (y2 - y1);

        double dx = px - closestX;
        double dy = py - closestY;
        return Math.sqrt(dx * dx + dy * dy);
    }

        public static boolean isPacketNearPort(Packet packet, Port targetPort, Wire wire) {
        if (packet == null || targetPort == null || wire == null || packet.getPosition() == null) {
            return false;
        }
        Point2D.Double packetPos = packet.getPosition();
        Point2D.Double portPos = targetPort.getAbsolutePositionAsPoint2D();
        double distanceToPortCenter = packetPos.distance(portPos);

        double arrivalTolerance = packet.getRadius() * 1.5; 

        if (distanceToPortCenter > arrivalTolerance) {
            return false;        
        }

        // Phase 2: Check alignment with actual wire path, not just straight line
        List<Point> pathPoints = wire.getPathPoints();
        if (pathPoints == null || pathPoints.size() < 2) {
            // Fallback to straight line check
            Point2D.Double wireStart = wire.getSourceAbsolutePosition();
            Point2D.Double wireEnd = wire.getDestinationAbsolutePosition();
            double distToWire = distanceToLineSegment(packetPos.x, packetPos.y, wireStart.x, wireStart.y, wireEnd.x, wireEnd.y);
            double toleranceForWireAlignment = packet.getRadius() * 2.0;
            return distToWire <= toleranceForWireAlignment;
        }

        // Check distance to the last segment (approaching the destination port)
        Point lastSegStart = pathPoints.get(pathPoints.size() - 2);
        Point lastSegEnd = pathPoints.get(pathPoints.size() - 1);
        
        double distToLastSegment = distanceToLineSegment(
            packetPos.x, packetPos.y, 
            lastSegStart.x, lastSegStart.y, 
            lastSegEnd.x, lastSegEnd.y
        );
        
        double toleranceForWireAlignment = packet.getRadius() * 2.0;
        return distToLastSegment <= toleranceForWireAlignment;
    }
}