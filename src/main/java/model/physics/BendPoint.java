package model.physics;

import java.awt.geom.Point2D;
import java.util.UUID;

/**
 * Represents a bend point on a curved wire.
 * Phase 2 requirement: Each wire can have up to 3 bend points, costing 1 coin each.
 */
public class BendPoint {
    private final String id;
    private Point2D.Double position;
    private final double maxRadius; // Maximum distance the bend point can be moved
    private boolean isActive;
    
    public static final double DEFAULT_MAX_RADIUS = 100.0; // pixels
    
    public BendPoint(Point2D.Double position, double maxRadius) {
        this.id = UUID.randomUUID().toString();
        this.position = new Point2D.Double(position.x, position.y);
        this.maxRadius = maxRadius;
        this.isActive = true;
    }
    
    public BendPoint(Point2D.Double position) {
        this(position, DEFAULT_MAX_RADIUS);
    }
    
    // Getters and setters
    public String getId() { return id; }
    public Point2D.Double getPosition() { return position; }
    public double getMaxRadius() { return maxRadius; }
    public boolean isActive() { return isActive; }
    
    public void setPosition(Point2D.Double newPosition) {
        this.position = new Point2D.Double(newPosition.x, newPosition.y);
    }
    
    public void setActive(boolean active) {
        this.isActive = active;
    }
    
    /**
     * Check if a point is within the moveable radius of this bend point
     */
    public boolean isWithinRadius(Point2D.Double point, Point2D.Double wireCenter) {
        double distanceFromCenter = wireCenter.distance(point);
        return distanceFromCenter <= maxRadius;
    }
    
    /**
     * Constrain a position to be within the maximum radius from the wire center
     */
    public Point2D.Double constrainPosition(Point2D.Double desiredPosition, Point2D.Double wireCenter) {
        double distance = wireCenter.distance(desiredPosition);
        if (distance <= maxRadius) {
            return new Point2D.Double(desiredPosition.x, desiredPosition.y);
        }
        
        // Calculate constrained position on the radius boundary
        double ratio = maxRadius / distance;
        double constrainedX = wireCenter.x + (desiredPosition.x - wireCenter.x) * ratio;
        double constrainedY = wireCenter.y + (desiredPosition.y - wireCenter.y) * ratio;
        
        return new Point2D.Double(constrainedX, constrainedY);
    }
    
    @Override
    public String toString() {
        return String.format("BendPoint{id='%s', pos=(%.1f, %.1f), radius=%.1f, active=%s}", 
                           id, position.x, position.y, maxRadius, isActive);
    }
}
