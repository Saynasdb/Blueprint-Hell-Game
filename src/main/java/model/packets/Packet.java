package model.packets;

import model.networks.NetworkSystem;
import model.networks.Port;
import model.networks.Wire;
import model.physics.Vector;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Abstract base class for all packet types
 * Contains common packet functionality and properties
 * Cannot be instantiated directly - use specific packet types
 */
public abstract class Packet {
    protected String id;
    protected Point2D.Double position;
    protected double noise;
    protected Vector velocity;
    protected PacketState state;
    protected Wire currentWire;
    protected NetworkSystem networkSystem;
    protected PacketAndPortShape shape;
    protected int logicalRadius;  // Original size for game logic (packet loss, etc.)
    protected int radius;         // Actual physical size for rendering and collision

    // Movement and wire navigation
    protected Port targetPort;
    protected Port originPort;
    protected double progressOnWire;
    
    // Physics properties
    protected Vector displacementVelocity;
    protected double maxNoise;
    protected boolean knockedOffWire;
    protected double currentSpeed;
    protected double effectiveMaxSpeed;
    
    // Phase 2: Packet timeout on wires
    protected long timeOnWireStart = 0;
    protected static final long WIRE_TIMEOUT_MS = 15000; // 15 seconds timeout
    
    // Bulk packet tracking for merge operations
    protected String originalBulkPacketId;
    protected String originalBulkPacketType; // "SmallBulkPacket" or "BigBulkPacket"
    
    // Trojan packet flag - set by sabotage systems, cleared by anti-trojan systems
    protected boolean isTrojan;

    // Constants
    public static final double MAX_SPEED = 2.0;
    public static final double ACCELERATION = 0.1;
    public static final double DECELERATION = 0.2;
    public static final int DEFAULT_RADIUS = 8;
    public static final double DEFAULT_MAX_NOISE = 100.0;
    public static final double COLLISION_NOISE_INCREMENT = 80.0;
    
    // Size scaling constant - multiplier for visual/physical size vs logical size
    public static final double PHYSICAL_SIZE_MULTIPLIER = 3.0;
    
    // Physics constants
    private static final double DISPLACEMENT_DECAY_RATE = 0.35;
    public static final double MIN_DISPLACEMENT_VELOCITY_MAGNITUDE = 0.01;
    private static final double IMPACT_FORCE_TO_VELOCITY_SCALE = 0.25; // Further increased for dramatic collision effects
    private static final double MAX_DISPLACEMENT_VELOCITY = 5.0; // Increased for more dramatic collision separation
    private static final double WORLD_FRICTION_COEFFICIENT = 0.20;

    public Packet(Point2D.Double position, PacketAndPortShape shape, int radius) {
        this.id = UUID.randomUUID().toString();
        this.position = new Point2D.Double(position.x, position.y);
        this.shape = shape;
        this.logicalRadius = (radius > 0) ? radius : DEFAULT_RADIUS;
        this.radius = (int) Math.round(this.logicalRadius * PHYSICAL_SIZE_MULTIPLIER);
        this.state = PacketState.IN_NETWORK_SYSTEM;
        this.progressOnWire = 0.0;
        this.noise = 0.0;
        this.maxNoise = DEFAULT_MAX_NOISE;
        this.displacementVelocity = new Vector(0, 0);
        this.knockedOffWire = false;
        this.velocity = new Vector(0, 0);
        this.currentSpeed = 0.0;
        this.effectiveMaxSpeed = MAX_SPEED;
        this.isTrojan = false;
    }

    // Additional constructors for compatibility
    public Packet(Point2D.Double position, PacketAndPortShape shape) {
        this(position, shape, DEFAULT_RADIUS);
    }

    public Packet(double x, double y, PacketAndPortShape shape, int radius) {
        this(new Point2D.Double(x, y), shape, radius);
    }

    public Packet(double x, double y, PacketAndPortShape shape) {
        this(new Point2D.Double(x, y), shape, DEFAULT_RADIUS);
    }

    // Methods that can be overridden by specific packet types
    public String getPacketTypeName() {
        return "Packet";
    }
    
    public Color getTypeSpecificColor() {
        return shape != null ? shape.getColor() : Color.WHITE;
    }
    
    public int getCoinValue() {
        // Trojan packets have negative value
        if (isTrojan) {
            return -1;
        }
        return shape != null ? shape.getCoinValue() : 1;
    }
    
    public boolean canBecomeBulkPacket() {
        return true;
    }
    
    public double getMaxSpeedMultiplier() {
        return 1.0;
    }
    
    public boolean isVulnerableToSpySystem() {
        return !isTrojan; // Trojan packets are not affected by spy systems
    }
    
    public boolean isVulnerableToSabotageSystem() {
        return !isTrojan; // Trojan packets are not affected by sabotage systems
    }

    // Common packet behavior methods
    public void addNoise(double amount) {
        this.noise = Math.min(this.maxNoise, this.noise + amount);
    }
    
    public boolean shouldBeLostDueToNoise() {
        return this.noise >= this.maxNoise;
    }
    
    public double getNoisePercentage() {
        return (this.noise / this.maxNoise) * 100.0;
    }
    
    public void resetNoise() {
        this.noise = 0.0;
    }

    public void applyImpactForce(Vector forceFromCollisionOrWave) {
        Vector velocityImpulse = forceFromCollisionOrWave.multiply(IMPACT_FORCE_TO_VELOCITY_SCALE);
        this.displacementVelocity = this.displacementVelocity.add(velocityImpulse);

        if (this.displacementVelocity.magnitude() > MAX_DISPLACEMENT_VELOCITY) {
            this.displacementVelocity = this.displacementVelocity.normalize().multiply(MAX_DISPLACEMENT_VELOCITY);
        }
    }
    
    public void applyDisplacementAndNoiseEffects() {
        if (displacementVelocity.magnitude() > MIN_DISPLACEMENT_VELOCITY_MAGNITUDE) {
            if (this.position != null) {
                this.position.setLocation(this.position.getX() + displacementVelocity.getX(),
                                          this.position.getY() + displacementVelocity.getY());
            }

            displacementVelocity = displacementVelocity.multiply(1.0 - DISPLACEMENT_DECAY_RATE);
            if (displacementVelocity.magnitude() < MIN_DISPLACEMENT_VELOCITY_MAGNITUDE) {
                displacementVelocity = new Vector(0, 0);
            }
        } else if (displacementVelocity.magnitude() != 0) {
            displacementVelocity = new Vector(0, 0);
        }

        if (this.state != PacketState.LOST && this.state != PacketState.DELIVERED && noise >= maxNoise) {
            this.setState(PacketState.LOST);
            this.setKnockedOffWire(true);
            if (this.originPort != null) { 
                this.originPort.setInUse(false);
            }
        }
    }

    public void initializeForWireMovement(Port originPort) {
        PacketAndPortShape packetShape = this.getShape();
        PacketAndPortShape portShape = originPort.getShape();
        boolean isCompatible = (packetShape == portShape);

        this.effectiveMaxSpeed = MAX_SPEED * getMaxSpeedMultiplier();
        this.currentSpeed = 0.0;
        this.timeOnWireStart = System.currentTimeMillis(); // Start timeout timer

        // Enhanced movement mechanics as per blueprint
        if (packetShape == PacketAndPortShape.SQUARE) {
            // Square packets: half speed from compatible, normal from incompatible
            if (isCompatible) {
                this.effectiveMaxSpeed = (MAX_SPEED * getMaxSpeedMultiplier()) / 2.0;
            } else {
                this.effectiveMaxSpeed = MAX_SPEED * getMaxSpeedMultiplier();
            }
        } else if (packetShape == PacketAndPortShape.TRIANGLE) {
            // Triangle packets: constant speed from compatible, accelerated from incompatible
            if (isCompatible) {
                this.effectiveMaxSpeed = MAX_SPEED * getMaxSpeedMultiplier();
                this.currentSpeed = MAX_SPEED * getMaxSpeedMultiplier(); // Start at max speed
            } else {
                // Accelerated movement from incompatible ports
                this.effectiveMaxSpeed = MAX_SPEED * getMaxSpeedMultiplier() * 1.5;
                this.currentSpeed = 0.0; // Start slow but accelerate faster
            }
        } else if (packetShape == PacketAndPortShape.CIRCLE) {
            // Circle packets: constant acceleration from compatible, deceleration from incompatible
            if (isCompatible) {
                this.effectiveMaxSpeed = MAX_SPEED * getMaxSpeedMultiplier();
                this.currentSpeed = 0.0; // Start with constant acceleration
            } else {
                // Deceleration movement from incompatible ports
                this.effectiveMaxSpeed = MAX_SPEED * getMaxSpeedMultiplier() * 0.8;
                this.currentSpeed = this.effectiveMaxSpeed; // Start fast but decelerate
            }
        }
    }

    public void updateCurrentSpeedOnWire(double speedFactor, Wire wire) {
        updateCurrentSpeedOnWire(speedFactor, wire, false);
    }
    
    public void updateCurrentSpeedOnWire(double speedFactor, Wire wire, boolean accelerationDisabled) {
        if (wire == null || state != PacketState.ON_WIRE) {
            return;
        }

        double wireLength = wire.getLength();
        if (wireLength < 0.001) {
            this.currentSpeed = 0.0;
            return;
        }

        // Handle type-specific movement patterns
        PacketAndPortShape packetShape = this.getShape();
        Port originPort = this.getOriginPort();
        boolean isIncompatibleOrigin = (originPort != null && originPort.getShape() != packetShape);
        
        double distanceToStopPixels = (currentSpeed * currentSpeed) / (2 * DECELERATION);
        double remainingDistancePixels = (1.0 - progressOnWire) * wireLength;

        boolean shouldDecelerate = false;
        if (currentSpeed > 0 && remainingDistancePixels <= distanceToStopPixels && progressOnWire < 1.0) {
            shouldDecelerate = true;
        }
        
        // Scroll of Aergia effect: if acceleration is disabled, maintain constant speed
        if (accelerationDisabled) {
            // Keep current speed constant (no acceleration or deceleration)
            return;
        }
        
        // Type-specific movement behavior
        if (packetShape == PacketAndPortShape.TRIANGLE && isIncompatibleOrigin) {
            // Triangle from incompatible: enhanced acceleration
            if (!shouldDecelerate && progressOnWire < 1.0) {
                currentSpeed += ACCELERATION * 2.0 * speedFactor; // Double acceleration
                if (currentSpeed > this.effectiveMaxSpeed) currentSpeed = this.effectiveMaxSpeed;
            } else if (shouldDecelerate) {
                currentSpeed -= DECELERATION * speedFactor;
                if (currentSpeed < 0) currentSpeed = 0;
            }
        } else if (packetShape == PacketAndPortShape.CIRCLE && isIncompatibleOrigin) {
            // Circle from incompatible: deceleration pattern
            if (progressOnWire < 1.0) {
                currentSpeed -= DECELERATION * 0.5 * speedFactor; // Gradual deceleration
                if (currentSpeed < this.effectiveMaxSpeed * 0.3) {
                    currentSpeed = this.effectiveMaxSpeed * 0.3; // Minimum speed
                }
            }
        } else {
            // Standard movement pattern
            if (shouldDecelerate) {
                currentSpeed -= DECELERATION * speedFactor;
                if (currentSpeed < 0) currentSpeed = 0;
            } else {
                if (progressOnWire < 1.0) {
                    currentSpeed += ACCELERATION * speedFactor;
                    if (currentSpeed > this.effectiveMaxSpeed) currentSpeed = this.effectiveMaxSpeed;
                }
            }
        }
        
        if (progressOnWire >= 1.0) {
            currentSpeed = 0.0;
        }
    }

    public List<Point2D.Double> getVertices() {
        if (shape == null || position == null) {
            return new ArrayList<>();
        }
        int numberOfSides = shape.getNumberOfSides();
        Point2D.Double center = this.position;
        // Use the physical radius directly (already scaled)
        double currentRadius = this.radius;

        List<Point2D.Double> vertices = new ArrayList<>(numberOfSides);
        double angleIncrement = 2 * Math.PI / numberOfSides;
        double initialAngle = 0;

        if (numberOfSides == 4) {
            initialAngle = Math.PI / 4;
        } else if (numberOfSides == 3) {
            initialAngle = -Math.PI / 2;
        }

        for (int i = 0; i < numberOfSides; i++) {
            double angle = initialAngle + i * angleIncrement;
            double x = center.getX() + currentRadius * Math.cos(angle);
            double y = center.getY() + currentRadius * Math.sin(angle);
            vertices.add(new Point2D.Double(x, y));
        }
        return vertices;
    }

    public Color getColor() {
        // Trojan packets are always shown as black
        if (isTrojan) {
            return Color.BLACK;
        }
        
        if (shape != null) {
            Color baseColor = getTypeSpecificColor();
            
            if (noise > 0) {
                double noiseRatio = Math.min(1.0, noise / maxNoise);
                int red = Math.min(255, (int)(baseColor.getRed() + (255 - baseColor.getRed()) * noiseRatio));
                int green = (int)(baseColor.getGreen() * (1.0 - noiseRatio * 0.5));
                int blue = (int)(baseColor.getBlue() * (1.0 - noiseRatio * 0.5));
                return new Color(red, green, blue);
            }
            
            return baseColor;
        }
        return Color.WHITE;
    }

    public void freeOriginPort() {
        if (originPort != null && originPort.isInUse()) {
            originPort.setInUse(false);
        }
    }

    /**
     * Apply world friction to reduce velocity when packet is knocked off wire
     */
    public void applyWorldFriction() {
        if (displacementVelocity.magnitude() > 0) {
            displacementVelocity = displacementVelocity.multiply(1.0 - WORLD_FRICTION_COEFFICIENT);
            if (displacementVelocity.magnitude() < MIN_DISPLACEMENT_VELOCITY_MAGNITUDE) {
                displacementVelocity = new Vector(0, 0);
            }
        }
        
        if (velocity.magnitude() > 0) {
            velocity = velocity.multiply(1.0 - WORLD_FRICTION_COEFFICIENT);
            if (velocity.magnitude() < MIN_DISPLACEMENT_VELOCITY_MAGNITUDE) {
                velocity = new Vector(0, 0);
            }
        }
        
        // Also reduce current speed
        currentSpeed *= (1.0 - WORLD_FRICTION_COEFFICIENT);
        if (currentSpeed < 0.01) {
            currentSpeed = 0.0;
        }
    }
    
    /**
     * Realign packet center to wire (Scroll of Eliphas effect)
     */
    public void realignCenterToWire() {
        if (currentWire == null || state != PacketState.ON_WIRE) {
            return;
        }
        
        // Get the correct position on the wire based on progress
        java.awt.Point wirePosition = currentWire.getPointAt(progressOnWire);
        
        // Smoothly move packet center back to wire position
        if (position != null && wirePosition != null) {
            double dx = wirePosition.x - position.x;
            double dy = wirePosition.y - position.y;
            double distance = Math.sqrt(dx * dx + dy * dy);
            
            if (distance > 1.0) { // Only realign if significantly displaced
                // Move 20% of the way back to the wire per frame for smooth animation
                double moveX = dx * 0.2;
                double moveY = dy * 0.2;
                setPosition(position.x + moveX, position.y + moveY);
                
                // Also reduce displacement velocity
                displacementVelocity = displacementVelocity.multiply(0.8);
            }
        }
    }

    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    // Override equals and hashCode to compare packets by ID for proper duplicate detection
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || !(obj instanceof Packet)) return false;
        Packet other = (Packet) obj;
        return id != null ? id.equals(other.id) : other.id == null;
    }
    
    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : 0;
    }
    public Point2D.Double getPosition() { return position; }
    public void setPosition(Point2D.Double position) { this.position = position; }
    public void setPosition(double x, double y) {
        if (this.position == null) {
            this.position = new Point2D.Double(x,y);
        } else {
            this.position.setLocation(x,y);
        }
    }
    public PacketAndPortShape getShape() { return shape; }
    public int getRadius() { return radius; } // Physical radius for rendering/collision
    public int getLogicalRadius() { return logicalRadius; } // Original size for game logic
    public void setLogicalRadius(int logicalRadius) { 
        this.logicalRadius = logicalRadius; 
        this.radius = (int) Math.round(logicalRadius * PHYSICAL_SIZE_MULTIPLIER);
    }
    public PacketState getState() { return state; }
    public void setState(PacketState state) { this.state = state; }
    public Wire getCurrentWire() { return currentWire; }
    public void setCurrentWire(Wire wire) { this.currentWire = wire; }
    public NetworkSystem getNetworkSystem() { return networkSystem; }
    public void setNetworkSystem(NetworkSystem networkSystem) { this.networkSystem = networkSystem; }
    public Port getTargetPort() { return targetPort; }
    public void setTargetPort(Port targetPort) { this.targetPort = targetPort; }
    public Port getOriginPort() { return originPort; }
    public void setOriginPort(Port originPort) { this.originPort = originPort; }
    public double getProgressOnWire() { return progressOnWire; }
    public void setProgressOnWire(double progressOnWire) { this.progressOnWire = progressOnWire; }
    public double getNoise() { return noise; }
    public void setNoise(double noise) { this.noise = Math.max(0, Math.min(maxNoise, noise)); }
    public double getMaxNoise() { return maxNoise; }
    public void setMaxNoise(double maxNoise) { this.maxNoise = maxNoise; }
    public Vector getVelocity() { return velocity; }
    public void setVelocity(Vector velocity) { this.velocity = velocity; }
    public Vector getDisplacementVelocity() { return displacementVelocity; }
    public double getCurrentSpeed() { return currentSpeed; }
    public void setCurrentSpeed(double currentSpeed) { this.currentSpeed = currentSpeed; }
    public long getTimeOnWireStart() { return timeOnWireStart; }
    public void setTimeOnWireStart(long timeOnWireStart) { this.timeOnWireStart = timeOnWireStart; }
    public boolean isKnockedOffWire() { return knockedOffWire; }
    public void setKnockedOffWire(boolean knockedOff) { this.knockedOffWire = knockedOff; }
    public String getOriginalBulkPacketId() { return originalBulkPacketId; }
    public void setOriginalBulkPacketId(String originalBulkPacketId) { this.originalBulkPacketId = originalBulkPacketId; }
    public String getOriginalBulkPacketType() { return originalBulkPacketType; }
    public void setOriginalBulkPacketType(String originalBulkPacketType) { this.originalBulkPacketType = originalBulkPacketType; }
    public boolean isTrojan() { return isTrojan; }
    public void setTrojan(boolean trojan) { this.isTrojan = trojan; }
    
    
    /**
     * Check if packet has exceeded the maximum time allowed on wire
     */
    public boolean hasTimedOutOnWire() {
        if (timeOnWireStart == 0 || state != PacketState.ON_WIRE) {
            return false;
        }
        return (System.currentTimeMillis() - timeOnWireStart) > WIRE_TIMEOUT_MS;
    }


    @Override
    public String toString() {
        return getPacketTypeName() + "{" +
                "id='" + id + '\'' +
                ", shape=" + shape +
                ", state=" + state +
                ", position=" + (position != null ? String.format("(%.2f, %.2f)", position.getX(), position.getY()) : "null") +
                ", noise=" + String.format("%.1f", noise) +
                ", knockedOff=" + knockedOffWire +
                '}';
    }
}
