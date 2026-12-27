package com.example.data.syllabus

object NeetPhysicsSyllabus {
    val chapters: List<OfficialSyllabusChapter> = listOf(
        // ==================== CLASS 11 PHYSICS (UNITS 1–10) ====================
        OfficialSyllabusChapter(
            chapterId = "phy_11_u01",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 1: PHYSICS AND MEASUREMENT",
            chapterName = "Physics and Measurement",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u01_t01",
                    title = "Units and Systems of Measurement",
                    subtopics = listOf(
                        "Units of measurements",
                        "System of Units",
                        "SI Units",
                        "Fundamental and derived units"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u01_t02",
                    title = "Precision, Significant Figures and Errors",
                    subtopics = listOf(
                        "Least count",
                        "Significant figures",
                        "Errors in measurements"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u01_t03",
                    title = "Dimensional Analysis",
                    subtopics = listOf(
                        "Dimensions of physical quantities",
                        "Dimensional analysis and its applications"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_11_u02",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 2: KINEMATICS",
            chapterName = "Kinematics",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u02_t01",
                    title = "Motion in a Straight Line",
                    subtopics = listOf(
                        "Frame of reference",
                        "Motion in a straight line",
                        "Position-time graph",
                        "Speed and velocity",
                        "Uniform and non-uniform motion",
                        "Average speed and instantaneous velocity"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u02_t02",
                    title = "Uniformly Accelerated Motion",
                    subtopics = listOf(
                        "Uniformly accelerated motion",
                        "Velocity-time and position-time graphs",
                        "Relations for uniformly accelerated motion"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u02_t03",
                    title = "Scalars and Vectors",
                    subtopics = listOf(
                        "Scalars and vectors",
                        "Vector addition and subtraction",
                        "Scalar and vector products",
                        "Unit vector",
                        "Resolution of a vector"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u02_t04",
                    title = "Relative Velocity and Motion in a Plane",
                    subtopics = listOf(
                        "Relative velocity",
                        "Motion in a plane",
                        "Projectile motion",
                        "Uniform circular motion"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_11_u03",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 3: LAWS OF MOTION",
            chapterName = "Laws of Motion",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u03_t01",
                    title = "Newton's Laws and Conservation of Momentum",
                    subtopics = listOf(
                        "Force and inertia",
                        "Newton's First Law of motion",
                        "Momentum and Newton's Second Law of motion",
                        "Impulse",
                        "Newton's Third Law of motion",
                        "Law of conservation of linear momentum and its applications",
                        "Equilibrium of concurrent forces"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u03_t02",
                    title = "Friction",
                    subtopics = listOf(
                        "Static and kinetic friction",
                        "Laws of friction",
                        "Rolling friction"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u03_t03",
                    title = "Dynamics of Uniform Circular Motion",
                    subtopics = listOf(
                        "Centripetal force and its applications",
                        "Vehicle on a level circular road",
                        "Vehicle on a banked road"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_11_u04",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 4: WORK, ENERGY, AND POWER",
            chapterName = "Work, Energy, and Power",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u04_t01",
                    title = "Work, Energy and Power Fundamentals",
                    subtopics = listOf(
                        "Work done by a constant force and a variable force",
                        "Kinetic and potential energies",
                        "Work-energy theorem",
                        "Power"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u04_t02",
                    title = "Conservation of Mechanical Energy and Vertical Circle",
                    subtopics = listOf(
                        "Potential energy of a spring",
                        "Conservation of mechanical energy",
                        "Conservative and non-conservative forces",
                        "Motion in a vertical circle"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u04_t03",
                    title = "Collisions",
                    subtopics = listOf(
                        "Elastic collisions in one and two dimensions",
                        "Inelastic collisions in one and two dimensions"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_11_u05",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 5: ROTATIONAL MOTION",
            chapterName = "Rotational Motion",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u05_t01",
                    title = "Centre of Mass and Rotational Concepts",
                    subtopics = listOf(
                        "Centre of mass of a two-particle system",
                        "Centre of mass of a rigid body",
                        "Basic concepts of rotational motion"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u05_t02",
                    title = "Torque and Angular Momentum",
                    subtopics = listOf(
                        "Moment of a force and torque",
                        "Angular momentum",
                        "Conservation of angular momentum and its applications"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u05_t03",
                    title = "Moment of Inertia and Axes Theorems",
                    subtopics = listOf(
                        "Moment of inertia and radius of gyration",
                        "Values of moments of inertia for simple geometrical objects",
                        "Parallel and perpendicular axes theorems and their applications"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u05_t04",
                    title = "Rigid Body Equilibrium and Dynamics",
                    subtopics = listOf(
                        "Equilibrium of rigid bodies",
                        "Rigid body rotation and equations of rotational motion",
                        "Comparison of linear and rotational motions"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_11_u06",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 6: GRAVITATION",
            chapterName = "Gravitation",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u06_t01",
                    title = "Universal Law of Gravitation and Gravity",
                    subtopics = listOf(
                        "The universal law of gravitation",
                        "Acceleration due to gravity and its variation with altitude and depth"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u06_t02",
                    title = "Planetary Motion and Gravitational Potential",
                    subtopics = listOf(
                        "Kepler's laws of planetary motion",
                        "Gravitational potential energy",
                        "Gravitational potential"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u06_t03",
                    title = "Escape Velocity and Satellite Motion",
                    subtopics = listOf(
                        "Escape velocity",
                        "Motion of a satellite",
                        "Orbital velocity, time period and energy of satellite"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_11_u07",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 7: PROPERTIES OF SOLIDS AND LIQUIDS",
            chapterName = "Properties of Solids and Liquids",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u07_t01",
                    title = "Elastic Properties of Solids",
                    subtopics = listOf(
                        "Elastic behaviour and stress-strain relationship",
                        "Hooke's law",
                        "Young's modulus, bulk modulus and modulus of rigidity"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u07_t02",
                    title = "Fluid Pressure and Hydrostatics",
                    subtopics = listOf(
                        "Pressure due to a fluid column",
                        "Pascal's law and its applications",
                        "Effect of gravity on fluid pressure"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u07_t03",
                    title = "Viscosity and Fluid Dynamics",
                    subtopics = listOf(
                        "Viscosity, Stokes' law and terminal velocity",
                        "Streamline and turbulent flow, critical velocity",
                        "Bernoulli's principle and its applications"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u07_t04",
                    title = "Surface Energy and Surface Tension",
                    subtopics = listOf(
                        "Surface energy and surface tension",
                        "Angle of contact and excess of pressure across a curved surface",
                        "Applications of surface tension: drops, bubbles and capillary rise"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u07_t05",
                    title = "Thermal Properties and Calorimetry",
                    subtopics = listOf(
                        "Heat, temperature and thermal expansion",
                        "Specific heat capacity and calorimetry",
                        "Change of state and latent heat"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u07_t06",
                    title = "Heat Transfer",
                    subtopics = listOf(
                        "Conduction",
                        "Convection",
                        "Radiation"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_11_u08",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 8: THERMODYNAMICS",
            chapterName = "Thermodynamics",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u08_t01",
                    title = "Thermal Equilibrium and Zeroth Law",
                    subtopics = listOf(
                        "Thermal equilibrium",
                        "Zeroth law of thermodynamics",
                        "Concept of temperature",
                        "Heat, work and internal energy"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u08_t02",
                    title = "First Law of Thermodynamics",
                    subtopics = listOf(
                        "The first law of thermodynamics",
                        "Isothermal processes",
                        "Adiabatic processes"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u08_t03",
                    title = "Second Law of Thermodynamics",
                    subtopics = listOf(
                        "The second law of thermodynamics",
                        "Reversible and irreversible processes"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_11_u09",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 9: KINETIC THEORY OF GASES",
            chapterName = "Kinetic Theory of Gases",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u09_t01",
                    title = "Ideal Gas Equation and Kinetic Theory Model",
                    subtopics = listOf(
                        "Equation of state of a perfect gas",
                        "Work done on compressing a gas",
                        "Kinetic theory of gases assumptions",
                        "Concept of pressure"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u09_t02",
                    title = "Kinetic Interpretation of Temperature and Energy",
                    subtopics = listOf(
                        "Kinetic interpretation of temperature",
                        "RMS speed of gas molecules",
                        "Degrees of freedom",
                        "Law of equipartition of energy and applications to specific heat capacities of gases"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u09_t03",
                    title = "Mean Free Path and Avogadro's Number",
                    subtopics = listOf(
                        "Mean free path",
                        "Avogadro's number"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_11_u10",
            classLevel = 11,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 10: OSCILLATIONS AND WAVES",
            chapterName = "Oscillations and Waves",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_11_u10_t01",
                    title = "Periodic Motion and Simple Harmonic Motion",
                    subtopics = listOf(
                        "Oscillations and periodic motion: time period, frequency and displacement as a function of time",
                        "Periodic functions",
                        "Simple harmonic motion (S.H.M.) and its equation",
                        "Phase in S.H.M."
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u10_t02",
                    title = "Spring Oscillations, Energy in SHM and Pendulum",
                    subtopics = listOf(
                        "Oscillations of a spring: restoring force and force constant",
                        "Energy in S.H.M.: kinetic and potential energies",
                        "Simple pendulum: derivation of expression for its time period"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u10_t03",
                    title = "Wave Motion and Progressive Waves",
                    subtopics = listOf(
                        "Wave motion: longitudinal and transverse waves",
                        "Speed of a travelling wave",
                        "Displacement relation for a progressive wave"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_11_u10_t04",
                    title = "Superposition, Standing Waves and Beats",
                    subtopics = listOf(
                        "Principle of superposition of waves",
                        "Reflection of waves",
                        "Standing waves in strings and organ pipes",
                        "Fundamental mode and harmonics",
                        "Beats"
                    )
                )
            )
        ),

        // ==================== CLASS 12 PHYSICS (UNITS 11–20) ====================
        OfficialSyllabusChapter(
            chapterId = "phy_12_u11",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 11: ELECTROSTATICS",
            chapterName = "Electrostatics",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u11_t01",
                    title = "Electric Charges and Coulomb's Law",
                    subtopics = listOf(
                        "Conservation of charge",
                        "Coulomb's law forces between two point charges",
                        "Forces between multiple charges: superposition principle",
                        "Continuous charge distribution"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u11_t02",
                    title = "Electric Field and Electric Dipole",
                    subtopics = listOf(
                        "Electric field due to a point charge",
                        "Electric field lines",
                        "Electric dipole and electric field due to a dipole",
                        "Torque on a dipole in a uniform electric field"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u11_t03",
                    title = "Electric Flux and Gauss's Law",
                    subtopics = listOf(
                        "Electric flux",
                        "Gauss's law and field due to infinitely long uniformly charged straight wire",
                        "Field due to uniformly charged infinite plane sheet",
                        "Field due to uniformly charged thin spherical shell"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u11_t04",
                    title = "Electric Potential and Potential Energy",
                    subtopics = listOf(
                        "Electric potential for a point charge, electric dipole and system of charges",
                        "Potential difference and equipotential surfaces",
                        "Electrical potential energy of a system of two point charges and of an electric dipole"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u11_t05",
                    title = "Conductors, Dielectrics and Capacitors",
                    subtopics = listOf(
                        "Conductors and insulators",
                        "Dielectrics and electric polarization",
                        "Capacitors and capacitance; combinations in series and parallel",
                        "Capacitance of a parallel plate capacitor with and without dielectric medium",
                        "Energy stored in a capacitor"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_12_u12",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 12: CURRENT ELECTRICITY",
            chapterName = "Current Electricity",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u12_t01",
                    title = "Electric Current, Drift Velocity and Ohm's Law",
                    subtopics = listOf(
                        "Electric current",
                        "Drift velocity, mobility and their relation with electric current",
                        "Ohm's law and electrical resistance",
                        "V-I characteristics of ohmic and non-ohmic conductors",
                        "Electrical energy and power"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u12_t02",
                    title = "Resistivity and Resistor Combinations",
                    subtopics = listOf(
                        "Electrical resistivity and conductivity",
                        "Series and parallel combinations of resistors",
                        "Temperature dependence of resistance"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u12_t03",
                    title = "Cells, Kirchhoff's Laws and Bridge Circuits",
                    subtopics = listOf(
                        "Internal resistance, potential difference and emf of a cell",
                        "Combination of cells in series and parallel",
                        "Kirchhoff's laws and their applications",
                        "Wheatstone bridge",
                        "Metre bridge"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_12_u13",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 13: MAGNETIC EFFECTS OF CURRENT AND MAGNETISM",
            chapterName = "Magnetic Effects of Current and Magnetism",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u13_t01",
                    title = "Biot-Savart Law, Ampere's Law and Lorentz Force",
                    subtopics = listOf(
                        "Biot-Savart law and its application to a current carrying circular loop",
                        "Ampere's law and its applications to infinitely long straight wire and solenoid",
                        "Force on a moving charge in uniform magnetic and electric fields"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u13_t02",
                    title = "Forces on Conductors, Torque and Galvanometer",
                    subtopics = listOf(
                        "Force on a current-carrying conductor in a uniform magnetic field",
                        "Force between two parallel current-carrying conductors and definition of ampere",
                        "Torque experienced by a current loop in a uniform magnetic field",
                        "Moving coil galvanometer, its sensitivity and conversion to ammeter and voltmeter"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u13_t03",
                    title = "Magnetic Dipole and Magnetism in Matter",
                    subtopics = listOf(
                        "Current loop as a magnetic dipole and its magnetic dipole moment",
                        "Bar magnet as an equivalent solenoid and magnetic field lines",
                        "Magnetic field due to a bar magnet along its axis and perpendicular to its axis",
                        "Torque on a magnetic dipole in a uniform magnetic field",
                        "Para-, dia- and ferromagnetic substances with examples and effect of temperature"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_12_u14",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 14: ELECTROMAGNETIC INDUCTION AND ALTERNATING CURRENTS",
            chapterName = "Electromagnetic Induction and Alternating Currents",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u14_t01",
                    title = "Electromagnetic Induction and Inductance",
                    subtopics = listOf(
                        "Faraday's law of electromagnetic induction",
                        "Induced emf and current; Lenz's law",
                        "Eddy currents",
                        "Self and mutual inductance"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u14_t02",
                    title = "Alternating Currents and LCR Circuits",
                    subtopics = listOf(
                        "Peak and RMS values of alternating current and voltage",
                        "Reactance and impedance",
                        "LCR series circuit and resonance",
                        "Power in AC circuits and wattless current"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u14_t03",
                    title = "AC Generator and Transformer",
                    subtopics = listOf(
                        "AC generator",
                        "Transformer"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_12_u15",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 15: ELECTROMAGNETIC WAVES",
            chapterName = "Electromagnetic Waves",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u15_t01",
                    title = "Displacement Current and Properties of EM Waves",
                    subtopics = listOf(
                        "Displacement current",
                        "Electromagnetic waves and their characteristics",
                        "Transverse nature of electromagnetic waves"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u15_t02",
                    title = "Electromagnetic Spectrum and Applications",
                    subtopics = listOf(
                        "Electromagnetic spectrum: radio waves, microwaves, infrared, visible, ultraviolet, X-rays and gamma rays",
                        "Applications of electromagnetic waves"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_12_u16",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 16: OPTICS",
            chapterName = "Optics",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u16_t01",
                    title = "Reflection and Spherical Mirrors",
                    subtopics = listOf(
                        "Reflection of light",
                        "Spherical mirrors and mirror formula"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u16_t02",
                    title = "Refraction, Lenses and Total Internal Reflection",
                    subtopics = listOf(
                        "Refraction of light at plane and spherical surfaces",
                        "Thin lens formula and lens maker formula",
                        "Total internal reflection and its applications",
                        "Magnification, power of a lens and combination of thin lenses in contact"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u16_t03",
                    title = "Prism and Optical Instruments",
                    subtopics = listOf(
                        "Refraction of light through a prism",
                        "Microscope and its magnifying power",
                        "Astronomical telescope (reflecting and refracting) and their magnifying powers"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u16_t04",
                    title = "Wave Optics and Interference",
                    subtopics = listOf(
                        "Wavefront and Huygens' principle",
                        "Laws of reflection and refraction using Huygens' principle",
                        "Interference, Young's double-slit experiment and expression for fringe width",
                        "Coherent sources and sustained interference of light"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u16_t05",
                    title = "Diffraction and Polarization",
                    subtopics = listOf(
                        "Diffraction due to a single slit and width of central maximum",
                        "Polarization and plane-polarized light",
                        "Brewster's law",
                        "Uses of plane-polarized light and Polaroid"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_12_u17",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 17: DUAL NATURE OF MATTER AND RADIATION",
            chapterName = "Dual Nature of Matter and Radiation",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u17_t01",
                    title = "Photoelectric Effect",
                    subtopics = listOf(
                        "Dual nature of radiation",
                        "Photoelectric effect; Hertz and Lenard's observations",
                        "Einstein's photoelectric equation and particle nature of light"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u17_t02",
                    title = "Matter Waves",
                    subtopics = listOf(
                        "Wave nature of particles",
                        "de Broglie relation"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_12_u18",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 18: ATOMS AND NUCLEI",
            chapterName = "Atoms and Nuclei",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u18_t01",
                    title = "Atomic Structure and Hydrogen Spectrum",
                    subtopics = listOf(
                        "Alpha-particle scattering experiment",
                        "Rutherford's model of atom",
                        "Bohr model, energy levels and hydrogen spectrum"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u18_t02",
                    title = "Nuclei and Nuclear Energy",
                    subtopics = listOf(
                        "Composition and size of nucleus; atomic masses",
                        "Mass-energy relation and mass defect",
                        "Binding energy per nucleon and its variation with mass number",
                        "Nuclear fission and nuclear fusion"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_12_u19",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 19: ELECTRONIC DEVICES",
            chapterName = "Electronic Devices",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u19_t01",
                    title = "Semiconductors and Junction Diode",
                    subtopics = listOf(
                        "Semiconductors",
                        "Semiconductor diode: I-V characteristics in forward and reverse bias",
                        "Diode as a rectifier"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u19_t02",
                    title = "Optoelectronic and Zener Diodes",
                    subtopics = listOf(
                        "I-V characteristics of LED, photodiode and solar cell",
                        "Zener diode and Zener diode as a voltage regulator"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u19_t03",
                    title = "Logic Gates",
                    subtopics = listOf(
                        "OR, AND, NOT, NAND and NOR gates"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "phy_12_u20",
            classLevel = 12,
            subject = SyllabusSubject.PHYSICS,
            officialUnit = "UNIT 20: EXPERIMENTAL SKILLS",
            chapterName = "Experimental Skills",
            topics = listOf(
                SyllabusTopic(
                    topicId = "phy_12_u20_t01",
                    title = "Mechanical Measurements and Pendulum (Exp 1–4)",
                    subtopics = listOf(
                        "1. Vernier calipers: internal and external diameter and depth of a vessel",
                        "2. Screw gauge: thickness or diameter of thin sheet/wire",
                        "3. Simple pendulum: dissipation of energy by plotting amplitude squared vs time",
                        "4. Metre scale: mass of a given object by principle of moments"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u20_t02",
                    title = "Elasticity, Fluids, Sound and Heat Experiments (Exp 5–9)",
                    subtopics = listOf(
                        "5. Young's modulus of elasticity of a metallic wire",
                        "6. Surface tension of water by capillary rise and effect of detergents",
                        "7. Coefficient of viscosity of a viscous liquid by terminal velocity of a spherical body",
                        "8. Speed of sound in air at room temperature using a resonance tube",
                        "9. Specific heat capacity of a given solid and liquid by method of mixtures"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u20_t03",
                    title = "Electricity and Galvanometer Experiments (Exp 10–12)",
                    subtopics = listOf(
                        "10. Resistivity of the material of a given wire using a metre bridge",
                        "11. Resistance of a given wire using Ohm's law",
                        "12. Resistance and figure of merit of a galvanometer by half deflection method"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u20_t04",
                    title = "Optics Experiments (Exp 13–15)",
                    subtopics = listOf(
                        "13. Focal length of convex mirror, concave mirror and convex lens using parallax method",
                        "14. Plot of angle of deviation vs angle of incidence for a triangular prism",
                        "15. Refractive index of a glass slab using a travelling microscope"
                    )
                ),
                SyllabusTopic(
                    topicId = "phy_12_u20_t05",
                    title = "Semiconductor and Circuit Component Experiments (Exp 16–18)",
                    subtopics = listOf(
                        "16. Characteristic curves of a p-n junction diode in forward and reverse bias",
                        "17. Characteristic curves of a Zener diode and finding reverse breakdown voltage",
                        "18. Identification of diode, LED, resistor and capacitor from a mixed collection"
                    )
                )
            )
        )
    )
}
