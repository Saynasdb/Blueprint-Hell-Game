package model.physics;

import model.packets.Packet;
import utils.SoundManager;import java.awt.geom.Point2D;
public class CollisionEvent {
    private Packet packet1;
    private Packet packet2;
    private Point2D.Double collisionPoint;    private long timestamp;
    private double impactStrength;
    
    public CollisionEvent(Packet packet1, Packet packet2) {
        this.packet1 = packet1;
        this.packet2 = packet2;
        this.timestamp = System.currentTimeMillis();
        
        Point2D.Double p1Pos = packet1.getPosition();        Point2D.Double p2Pos = packet2.getPosition();
        this.collisionPoint = new Point2D.Double((p1Pos.getX() + p2Pos.getX()) / 2.0,
                                                 (p1Pos.getY() + p2Pos.getY()) / 2.0);
        
        this.impactStrength = calculateImpactStrength();
    }
    
        private double calculateImpactStrength() {
        // Physics-based collision calculation: Impact = f(mass, velocity, size)
        
        // Mass calculation: Use logical radius cubed for volume-based mass (more realistic)
        double mass1 = Math.pow(packet1.getLogicalRadius(), 3) * 0.1; // Volume-based mass
        double mass2 = Math.pow(packet2.getLogicalRadius(), 3) * 0.1;
        
        // Velocity magnitude for each packet
        double vel1 = Math.max(packet1.getCurrentSpeed(), 0.5); // Minimum velocity for stationary packets
        double vel2 = Math.max(packet2.getCurrentSpeed(), 0.5);
        
        // Momentum calculation: p = mv
        double momentum1 = mass1 * vel1;
        double momentum2 = mass2 * vel2;
        double totalMomentum = momentum1 + momentum2;
        
        // Kinetic energy: KE = 0.5 * m * v²
        double kineticEnergy1 = 0.5 * mass1 * vel1 * vel1;
        double kineticEnergy2 = 0.5 * mass2 * vel2 * vel2;
        double totalKineticEnergy = kineticEnergy1 + kineticEnergy2;
        
        // Size factor: Larger packets create bigger impacts due to contact area
        double contactArea = Math.min(packet1.getRadius(), packet2.getRadius()) * 0.1;
        
        // Combined impact strength based on physics
        double impactStrength = (totalMomentum * 5.0) + (totalKineticEnergy * 2.0) + (contactArea * 3.0);
        
        return Math.min(300.0, Math.max(30.0, impactStrength)); // Increased range for more dramatic effects
    }
    
        public void processCollision() {
        // Reduce noise amount to prevent immediate packet destruction
        // Bulk packets should survive multiple collisions before being destroyed
        double baseNoise = Math.min(Packet.COLLISION_NOISE_INCREMENT * 0.6, 40.0);
        double strengthNoise = impactStrength * 0.05; // Reduced impact on noise
        double noiseAmount = baseNoise + strengthNoise;
        
        packet1.addNoise(noiseAmount);
        packet2.addNoise(noiseAmount);
        
        SoundManager.playSound(SoundManager.SoundEffect.PACKET_DAMAGE);
        Point2D.Double p1Pos = packet1.getPosition();
        Point2D.Double p2Pos = packet2.getPosition();
        
        double dx = p2Pos.getX() - p1Pos.getX();
        double dy = p2Pos.getY() - p1Pos.getY();
        double distance = Math.sqrt(dx * dx + dy * dy);
        
        if (distance > 0.01) {
            // Physics-based separation forces with mass consideration
            double mass1 = Math.pow(packet1.getLogicalRadius(), 3) * 0.1;
            double mass2 = Math.pow(packet2.getLogicalRadius(), 3) * 0.1;
            double totalMass = mass1 + mass2;
            
            // Force distribution based on inverse mass (lighter objects get pushed more)
            double force1Ratio = mass2 / totalMass; // Lighter object gets more force
            double force2Ratio = mass1 / totalMass;
            
            // Base force from impact strength
            double baseForce = impactStrength * 0.8;
            
            // Calculate individual forces (Newton's third law with mass consideration)
            Vector separationForce1 = new Vector(-dx / distance, -dy / distance).multiply(baseForce * force1Ratio);
            Vector separationForce2 = new Vector(dx / distance, dy / distance).multiply(baseForce * force2Ratio);
            
            packet1.applyImpactForce(separationForce1);
            packet2.applyImpactForce(separationForce2);
        }
    }
    
        public ImpactWave createImpactWave() {
        return new ImpactWave(collisionPoint, impactStrength);
    }
    
    public Packet getPacket1() { return packet1; }
    public Packet getPacket2() { return packet2; }
    public Point2D.Double getCollisionPoint() { return new Point2D.Double(collisionPoint.getX(), collisionPoint.getY()); }    public long getTimestamp() { return timestamp; }
    public double getImpactStrength() { return impactStrength; }
    
    @Override
    public String toString() {
        return String.format("CollisionEvent{p1=%s, p2=%s, point=(%.2f, %.2f), strength=%.1f}", 
                           packet1.getId(), packet2.getId(), collisionPoint.getX(), collisionPoint.getY(), impactStrength);
    }
} 