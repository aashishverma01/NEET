package com.example.data.syllabus

object NeetChemistrySyllabus {
    val chapters: List<OfficialSyllabusChapter> = listOf(
        // ==================== PHYSICAL CHEMISTRY (UNITS 1–8) ====================
        OfficialSyllabusChapter(
            chapterId = "chem_11_phy_u01",
            classLevel = 11,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.PHYSICAL,
            officialUnit = "UNIT 1: SOME BASIC CONCEPTS IN CHEMISTRY",
            chapterName = "Some Basic Concepts in Chemistry",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_11_phy_u01_t01",
                    title = "Matter, Atomic Theory and Laws of Chemical Combination",
                    subtopics = listOf(
                        "Matter and its nature",
                        "Dalton's atomic theory",
                        "Concept of atom, molecule, element and compound",
                        "Laws of chemical combination"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u01_t02",
                    title = "Mole Concept, Formulae and Stoichiometry",
                    subtopics = listOf(
                        "Atomic and molecular masses",
                        "Mole concept and molar mass",
                        "Percentage composition",
                        "Empirical and molecular formulae",
                        "Chemical equations and stoichiometry"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_11_phy_u02",
            classLevel = 11,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.PHYSICAL,
            officialUnit = "UNIT 2: ATOMIC STRUCTURE",
            chapterName = "Atomic Structure",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_11_phy_u02_t01",
                    title = "Electromagnetic Radiation and Bohr Model",
                    subtopics = listOf(
                        "Nature of electromagnetic radiation and photoelectric effect",
                        "Spectrum of the hydrogen atom",
                        "Bohr model of a hydrogen atom: postulates, energy and radii derivations",
                        "Limitations of Bohr's model"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u02_t02",
                    title = "Dual Nature and Quantum Mechanical Model",
                    subtopics = listOf(
                        "Dual nature of matter and de Broglie's relationship",
                        "Heisenberg uncertainty principle",
                        "Elementary ideas of quantum mechanics and quantum mechanical model of the atom",
                        "Atomic orbitals as one-electron wave functions: variation of psi and psi-squared with r for 1s and 2s orbitals"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u02_t03",
                    title = "Quantum Numbers and Electronic Configuration",
                    subtopics = listOf(
                        "Principal, angular momentum, magnetic and spin quantum numbers and their significance",
                        "Shapes of s, p and d orbitals; electron spin",
                        "Aufbau principle, Pauli's exclusion principle and Hund's rule",
                        "Electronic configuration of elements and extra stability of half-filled and completely filled orbitals"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_11_phy_u03",
            classLevel = 11,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.PHYSICAL,
            officialUnit = "UNIT 3: CHEMICAL BONDING AND MOLECULAR STRUCTURE",
            chapterName = "Chemical Bonding and Molecular Structure",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_11_phy_u03_t01",
                    title = "Kossel-Lewis Approach and Ionic Bonding",
                    subtopics = listOf(
                        "Kossel-Lewis approach to chemical bond formation; ionic and covalent bonds",
                        "Formation of ionic bonds and factors affecting ionic bond formation",
                        "Calculation of lattice enthalpy"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u03_t02",
                    title = "Covalent Bonding and VSEPR Theory",
                    subtopics = listOf(
                        "Concept of electronegativity and Fajan's rule",
                        "Dipole moment",
                        "Valence Shell Electron Pair Repulsion (VSEPR) theory and shapes of simple molecules"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u03_t03",
                    title = "Valence Bond Theory and Hybridization",
                    subtopics = listOf(
                        "Quantum mechanical approach to covalent bonding: Valence Bond Theory",
                        "Concept of hybridization involving s, p and d orbitals",
                        "Resonance"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u03_t04",
                    title = "Molecular Orbital Theory, Metallic and Hydrogen Bonding",
                    subtopics = listOf(
                        "Molecular Orbital Theory: LCAOs, bonding and antibonding molecular orbitals, sigma and pi bonds",
                        "MO electronic configurations of homonuclear diatomic molecules",
                        "Bond order, bond length and bond energy",
                        "Elementary idea of metallic bonding",
                        "Hydrogen bonding and its applications"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_11_phy_u04",
            classLevel = 11,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.PHYSICAL,
            officialUnit = "UNIT 4: CHEMICAL THERMODYNAMICS",
            chapterName = "Chemical Thermodynamics",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_11_phy_u04_t01",
                    title = "Fundamentals of Thermodynamics",
                    subtopics = listOf(
                        "System and surroundings",
                        "Extensive and intensive properties",
                        "State functions and types of processes"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u04_t02",
                    title = "First Law and Thermochemistry",
                    subtopics = listOf(
                        "Concept of work, heat, internal energy and enthalpy",
                        "Heat capacity and molar heat capacity",
                        "Hess's law of constant heat summation",
                        "Enthalpies of bond dissociation, combustion, formation, atomization, sublimation, phase transition, hydration, ionization and solution"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u04_t03",
                    title = "Second Law and Spontaneity",
                    subtopics = listOf(
                        "Spontaneity of processes",
                        "Delta S of the universe and Delta G of the system as criteria for spontaneity",
                        "Standard Gibbs energy change (Delta G degree) and equilibrium constant"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_phy_u05",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.PHYSICAL,
            officialUnit = "UNIT 5: SOLUTIONS",
            chapterName = "Solutions",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_phy_u05_t01",
                    title = "Concentration Terms and Vapour Pressure",
                    subtopics = listOf(
                        "Methods of expressing concentration: molality, molarity, mole fraction, mass and volume percentage",
                        "Vapour pressure of solutions and Raoult's law",
                        "Ideal and non-ideal solutions; vapour pressure-composition plots"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_phy_u05_t02",
                    title = "Colligative Properties and Abnormal Molar Mass",
                    subtopics = listOf(
                        "Relative lowering of vapour pressure",
                        "Depression of freezing point and elevation of boiling point",
                        "Osmotic pressure and determination of molecular mass using colligative properties",
                        "Abnormal molar mass, van't Hoff factor and its significance"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_11_phy_u06",
            classLevel = 11,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.PHYSICAL,
            officialUnit = "UNIT 6: EQUILIBRIUM",
            chapterName = "Equilibrium",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_11_phy_u06_t01",
                    title = "Dynamic and Physical Equilibria",
                    subtopics = listOf(
                        "Meaning of equilibrium and concept of dynamic equilibrium",
                        "Solid-liquid, liquid-gas and solid-gas equilibria; Henry's law",
                        "General characteristics of physical equilibria"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u06_t02",
                    title = "Chemical Equilibrium",
                    subtopics = listOf(
                        "Law of chemical equilibrium and equilibrium constants (Kp and Kc)",
                        "Significance of Delta G and Delta G degree in chemical equilibrium",
                        "Factors affecting equilibrium: concentration, pressure, temperature and catalyst",
                        "Le Chatelier's principle"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_phy_u06_t03",
                    title = "Ionic Equilibrium",
                    subtopics = listOf(
                        "Weak and strong electrolytes and ionization of electrolytes",
                        "Arrhenius, Bronsted-Lowry and Lewis concepts of acids and bases",
                        "Acid-base equilibria (including multistage ionization), ionization constants and ionization of water",
                        "pH scale, common ion effect, hydrolysis of salts and pH of salt solutions",
                        "Solubility of sparingly soluble salts, solubility products and buffer solutions"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_phy_u07",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.PHYSICAL,
            officialUnit = "UNIT 7: REDOX REACTIONS AND ELECTROCHEMISTRY",
            chapterName = "Redox Reactions and Electrochemistry",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_phy_u07_t01",
                    title = "Redox Reactions",
                    subtopics = listOf(
                        "Electronic concepts of oxidation and reduction; redox reactions",
                        "Oxidation number and rules for assigning oxidation number",
                        "Balancing of redox reactions"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_phy_u07_t02",
                    title = "Electrolytic Conductance",
                    subtopics = listOf(
                        "Electrolytic and metallic conduction; conductance in electrolytic solutions",
                        "Molar conductivities and their variation with concentration",
                        "Kohlrausch's law and its applications"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_phy_u07_t03",
                    title = "Electrochemical Cells and Batteries",
                    subtopics = listOf(
                        "Electrolytic and Galvanic cells; types of electrodes and standard electrode potential",
                        "Half-cell and cell reactions; emf of a Galvanic cell and its measurement",
                        "Nernst equation and its applications",
                        "Relationship between cell potential and Gibbs energy change",
                        "Dry cell, lead accumulator and fuel cells"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_phy_u08",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.PHYSICAL,
            officialUnit = "UNIT 8: CHEMICAL KINETICS",
            chapterName = "Chemical Kinetics",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_phy_u08_t01",
                    title = "Reaction Rates, Order and Integrated Rate Laws",
                    subtopics = listOf(
                        "Rate of a chemical reaction and factors affecting rate (concentration, temperature, pressure, catalyst)",
                        "Elementary and complex reactions; order and molecularity",
                        "Rate law, rate constant and its units",
                        "Differential and integral forms of zero and first-order reactions, characteristics and half-lives"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_phy_u08_t02",
                    title = "Temperature Dependence and Collision Theory",
                    subtopics = listOf(
                        "Effect of temperature on rate of reactions",
                        "Arrhenius theory, activation energy and its calculation",
                        "Collision theory of bimolecular gaseous reactions (no derivation)"
                    )
                )
            )
        ),

        // ==================== INORGANIC CHEMISTRY (UNITS 9–12) ====================
        OfficialSyllabusChapter(
            chapterId = "chem_11_inorg_u09",
            classLevel = 11,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.INORGANIC,
            officialUnit = "UNIT 9: CLASSIFICATION OF ELEMENTS AND PERIODICITY IN PROPERTIES",
            chapterName = "Classification of Elements and Periodicity in Properties",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_11_inorg_u09_t01",
                    title = "Modern Periodic Table and Element Blocks",
                    subtopics = listOf(
                        "Modern periodic law and present form of the periodic table",
                        "s, p, d and f block elements"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_inorg_u09_t02",
                    title = "Periodic Trends in Properties",
                    subtopics = listOf(
                        "Atomic and ionic radii",
                        "Ionization enthalpy and electron gain enthalpy",
                        "Valence, oxidation states and chemical reactivity"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_inorg_u10",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.INORGANIC,
            officialUnit = "UNIT 10: P-BLOCK ELEMENTS",
            chapterName = "p-Block Elements (Group 13 to Group 18)",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_inorg_u10_t01",
                    title = "Group 13 to Group 18 General Trends",
                    subtopics = listOf(
                        "Electronic configuration of Group 13 to Group 18 elements",
                        "General trends in physical and chemical properties across the periods and down the groups",
                        "Unique behaviour of the first element in each group"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_inorg_u11",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.INORGANIC,
            officialUnit = "UNIT 11: d- and f-BLOCK ELEMENTS",
            chapterName = "d- and f-Block Elements",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_inorg_u11_t01",
                    title = "Transition Elements",
                    subtopics = listOf(
                        "General introduction, electronic configuration, occurrence and characteristics",
                        "First-row transition elements trends: physical properties, ionization enthalpy, oxidation states, atomic radii, colour",
                        "Catalytic behaviour, magnetic properties, complex formation, interstitial compounds and alloy formation",
                        "Preparation, properties and uses of K2Cr2O7 and KMnO4"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_inorg_u11_t02",
                    title = "Inner Transition Elements (Lanthanoids & Actinoids)",
                    subtopics = listOf(
                        "Lanthanoids: electronic configuration, oxidation states and lanthanoid contraction",
                        "Actinoids: electronic configuration and oxidation states"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_inorg_u12",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.INORGANIC,
            officialUnit = "UNIT 12: CO-ORDINATION COMPOUNDS",
            chapterName = "Co-ordination Compounds",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_inorg_u12_t01",
                    title = "Werner's Theory, Nomenclature and Isomerism",
                    subtopics = listOf(
                        "Introduction to coordination compounds and Werner's theory",
                        "Ligands, coordination number, denticity and chelation",
                        "IUPAC nomenclature of mononuclear co-ordination compounds",
                        "Isomerism in co-ordination compounds"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_inorg_u12_t02",
                    title = "Bonding and Applications",
                    subtopics = listOf(
                        "Valence bond approach to bonding",
                        "Basic ideas of Crystal Field Theory, colour and magnetic properties",
                        "Importance of co-ordination compounds in qualitative analysis, metal extraction and biological systems"
                    )
                )
            )
        ),

        // ==================== ORGANIC CHEMISTRY (UNITS 13–20) ====================
        OfficialSyllabusChapter(
            chapterId = "chem_11_org_u13",
            classLevel = 11,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.ORGANIC,
            officialUnit = "UNIT 13: PURIFICATION AND CHARACTERISATION OF ORGANIC COMPOUNDS",
            chapterName = "Purification and Characterisation of Organic Compounds",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_11_org_u13_t01",
                    title = "Purification Methods",
                    subtopics = listOf(
                        "Crystallization, sublimation and distillation",
                        "Differential extraction and chromatography: principles and applications"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_org_u13_t02",
                    title = "Qualitative and Quantitative Organic Analysis",
                    subtopics = listOf(
                        "Qualitative analysis: detection of nitrogen, sulphur, phosphorus and halogens",
                        "Quantitative analysis (basic principles): estimation of carbon, hydrogen, nitrogen, halogens, sulphur and phosphorus",
                        "Calculations of empirical and molecular formulae; numerical problems in organic quantitative analysis"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_11_org_u14",
            classLevel = 11,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.ORGANIC,
            officialUnit = "UNIT 14: SOME BASIC PRINCIPLES OF ORGANIC CHEMISTRY",
            chapterName = "Some Basic Principles of Organic Chemistry",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_11_org_u14_t01",
                    title = "Carbon Tetravalency, Classification and Nomenclature",
                    subtopics = listOf(
                        "Tetravalency of carbon and shapes of simple molecules: s and p hybridization",
                        "Classification based on functional groups (halogens, oxygen, nitrogen, sulphur) and homologous series",
                        "Isomerism: structural and stereoisomerism",
                        "Nomenclature: Trivial and IUPAC"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_org_u14_t02",
                    title = "Reaction Mechanisms and Electronic Effects",
                    subtopics = listOf(
                        "Covalent bond fission: homolytic and heterolytic",
                        "Free radicals, carbocations, carbanions and their stability; electrophiles and nucleophiles",
                        "Electronic displacement: inductive effect, electromeric effect, resonance and hyperconjugation",
                        "Common types of organic reactions: substitution, addition, elimination and rearrangement"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_11_org_u15",
            classLevel = 11,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.ORGANIC,
            officialUnit = "UNIT 15: HYDROCARBONS",
            chapterName = "Hydrocarbons",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_11_org_u15_t01",
                    title = "Classification and Alkanes",
                    subtopics = listOf(
                        "Classification, isomerism, IUPAC nomenclature, general methods of preparation, properties and reactions",
                        "Alkanes conformations: Sawhorse and Newman projections of ethane",
                        "Mechanism of halogenation of alkanes"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_org_u15_t02",
                    title = "Alkenes and Alkynes",
                    subtopics = listOf(
                        "Alkenes: geometrical isomerism and mechanism of electrophilic addition",
                        "Addition of hydrogen, halogens, water and hydrogen halides (Markownikoff's rule and peroxide effect)",
                        "Ozonolysis and polymerization of alkenes",
                        "Alkynes: acidic character, addition of hydrogen, halogens, water, hydrogen halides and polymerization"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_11_org_u15_t03",
                    title = "Aromatic Hydrocarbons",
                    subtopics = listOf(
                        "Nomenclature, benzene structure and aromaticity",
                        "Mechanism of electrophilic substitution: halogenation and nitration",
                        "Friedel-Craft's alkylation and acylation",
                        "Directive influence of functional group in mono-substituted benzene"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_org_u16",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.ORGANIC,
            officialUnit = "UNIT 16: ORGANIC COMPOUNDS CONTAINING HALOGENS",
            chapterName = "Organic Compounds Containing Halogens",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_org_u16_t01",
                    title = "Haloalkanes and Haloarenes Reactions",
                    subtopics = listOf(
                        "General methods of preparation, properties and reactions",
                        "Nature of C-X bond",
                        "Mechanisms of substitution reactions"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_org_u16_t02",
                    title = "Polyhalogen Compounds and Environmental Effects",
                    subtopics = listOf(
                        "Uses and environmental effects of chloroform, iodoform, freons and DDT"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_org_u17",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.ORGANIC,
            officialUnit = "UNIT 17: ORGANIC COMPOUNDS CONTAINING OXYGEN",
            chapterName = "Organic Compounds Containing Oxygen",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_org_u17_t01",
                    title = "Alcohols, Phenols and Ethers",
                    subtopics = listOf(
                        "General methods of preparation, properties, reactions and uses",
                        "Alcohols: identification of primary, secondary and tertiary alcohols; mechanism of dehydration",
                        "Phenols: acidic nature, electrophilic substitution (halogenation, nitration, sulphonation) and Reimer-Tiemann reaction",
                        "Ethers: structure"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_org_u17_t02",
                    title = "Aldehydes and Ketones",
                    subtopics = listOf(
                        "Nature of carbonyl group, nucleophilic addition to >C=O group and relative reactivities",
                        "Nucleophilic addition reactions (HCN, NH3 and its derivatives) and Grignard reagent",
                        "Oxidation and reduction (Wolff-Kishner and Clemmensen)",
                        "Acidity of alpha-hydrogen, aldol condensation, Cannizzaro reaction and haloform reaction",
                        "Chemical tests to distinguish between aldehydes and ketones"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_org_u17_t03",
                    title = "Carboxylic Acids",
                    subtopics = listOf(
                        "Acidic strength and factors affecting it"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_org_u18",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.ORGANIC,
            officialUnit = "UNIT 18: ORGANIC COMPOUNDS CONTAINING NITROGEN",
            chapterName = "Organic Compounds Containing Nitrogen",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_org_u18_t01",
                    title = "Amines",
                    subtopics = listOf(
                        "General methods of preparation, properties, reactions and uses",
                        "Nomenclature, classification and structure",
                        "Basic character and identification of primary, secondary and tertiary amines"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_org_u18_t02",
                    title = "Diazonium Salts",
                    subtopics = listOf(
                        "Importance of diazonium salts in synthetic organic chemistry"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_org_u19",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.ORGANIC,
            officialUnit = "UNIT 19: BIOMOLECULES",
            chapterName = "Biomolecules",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_org_u19_t01",
                    title = "Carbohydrates",
                    subtopics = listOf(
                        "General introduction and importance of biomolecules",
                        "Classification: aldoses and ketoses",
                        "Monosaccharides (glucose and fructose)",
                        "Constituent monosaccharides of oligosaccharides (sucrose, lactose and maltose)"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_org_u19_t02",
                    title = "Proteins and Enzymes",
                    subtopics = listOf(
                        "Elementary idea of alpha-amino acids, peptide bond and polypeptides",
                        "Primary, secondary, tertiary and quaternary structure of proteins (qualitative idea)",
                        "Denaturation of proteins and enzymes"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_org_u19_t03",
                    title = "Vitamins, Nucleic Acids and Hormones",
                    subtopics = listOf(
                        "Vitamins: classification and functions",
                        "Nucleic acids: chemical constitution of DNA and RNA and biological functions",
                        "Hormones (general introduction)"
                    )
                )
            )
        ),
        OfficialSyllabusChapter(
            chapterId = "chem_12_org_u20",
            classLevel = 12,
            subject = SyllabusSubject.CHEMISTRY,
            chemistryBranch = ChemistryBranch.ORGANIC,
            officialUnit = "UNIT 20: PRINCIPLES RELATED TO PRACTICAL CHEMISTRY",
            chapterName = "Principles Related to Practical Chemistry",
            topics = listOf(
                SyllabusTopic(
                    topicId = "chem_12_org_u20_t01",
                    title = "Organic Element & Functional Group Detection",
                    subtopics = listOf(
                        "Detection of extra elements (nitrogen, sulphur, halogens) in organic compounds",
                        "Detection of hydroxyl (alcoholic and phenolic), carbonyl (aldehyde and ketone), carboxyl and amino groups"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_org_u20_t02",
                    title = "Preparations of Inorganic and Organic Compounds",
                    subtopics = listOf(
                        "Inorganic compounds: Mohr's salt and potash alum",
                        "Organic compounds: acetanilide, p-nitro acetanilide, aniline yellow and iodoform"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_org_u20_t03",
                    title = "Titrimetric Exercises and Qualitative Salt Analysis",
                    subtopics = listOf(
                        "Titrimetric exercises: acids, bases and indicators; oxalic acid vs KMnO4; Mohr's salt vs KMnO4",
                        "Qualitative salt analysis cations: Pb2+, Cu2+, Al3+, Fe3+, Zn2+, Ni2+, Ca2+, Ba2+, Mg2+, NH4+",
                        "Qualitative salt analysis anions: CO3 2-, S2-, SO4 2-, NO3-, NO2-, Cl-, Br-, I- (insoluble salts excluded)"
                    )
                ),
                SyllabusTopic(
                    topicId = "chem_12_org_u20_t04",
                    title = "Enthalpy, Colloids and Kinetics Experiments",
                    subtopics = listOf(
                        "1. Enthalpy of solution of CuSO4",
                        "2. Enthalpy of neutralization of strong acid and strong base",
                        "3. Preparation of lyophilic and lyophobic sols",
                        "4. Kinetic study of the reaction of iodide ions with hydrogen peroxide at room temperature"
                    )
                )
            )
        )
    )
}
