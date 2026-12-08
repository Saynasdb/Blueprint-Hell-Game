# Blueprint Hell

**Blueprint Hell** is a network simulation and real-time strategy game developed in **Java** for the Advanced Programming course at **Sharif University of Technology**. Acting as a network operator, players design resilient network topologies, manage limited wiring resources, and route diverse data packets safely across specialized nodes.

## Key Features & Architecture

* **Core Simulation & Physics Engine:**
  * Built with **Java Swing/AWT** following **OOP** and **MVC** architectural principles.
  * Features continuous accelerated packet motion, collision detection, radial impact shockwaves, wire-length constraints, and an in-game upgrade shop.
* **Advanced Network Mechanics & Persistence:**
  * Structured around **SOLID** principles and an **Event-Driven** design.
  * Implements non-linear curved wiring with bend points, specialized network systems (*VPN, Anti-Trojan, Spy, Saboteur, Distributor/Merger*), and multi-protocol packets (*Messenger, Protected, Confidential, Heavy*).
  * Supports real-time game state snapshots and persistence via **Java Serialization**.
* **Multiplayer & Client-Server Design:**
  * Designed for **1v1 competitive network operations**, automated packet wave generation, and persistent player progression.

## Project Documentation (Phase Specifications)
* [Phase 1 — Core Mechanics & Physics](https://docs.google.com/document/d/1IM43Vo06WkI4yLNKAFA2NqjePyP_jHqv3aLt0a243Pg/edit?tab=t.0)
* [Phase 2 — Advanced Systems & Curved Wiring](https://docs.google.com/document/d/1i5BDKcIMEj-lyooA8WMnCsbpL2Jc1AynG_QSGYYybuY/edit?tab=t.0)
* [Phase 3 — Multiplayer & Client-Server Architecture](https://docs.google.com/document/d/1bLXK8BgysyzgkEHUAzxPkEgen28k4cqE_qcz8R0ftvQ/edit?tab=t.0)

## Tech Stack
* **Language:** Java
* **Architecture & Patterns:** MVC, Event-Driven Design, SOLID, Serialization
* **Build Tool:** Apache Maven (`pom.xml`)
