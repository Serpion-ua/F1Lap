## Overview

Your task is to build a program that processes F1 drivers' lap time data.  

You'll read race lap times and compute driver averages for the race, optionally read pitstop data, compute average pitstop times and use both set of data to calculate total pit stop time loss.

This is designed to take around 60–90 minutes of focused work.

This assignment should be completed using Scala. Use your normal workflow and libraries.

Test-Driven Development (TDD) is a key principle at Sky, so please demonstrate your testing approach clearly.

---

## 1. What You'll Build

A **Command-line tool** that:

1. Reads CSV data for drivers' lap times (and optionally pit stop data).  

2. Calculates the average lap time per driver and identifies the fastest lap time.  

3. Optionally calculates the average pitstop time and identifies the fastest pitstop time 

4. Optionally calculates the total pit stop time loss for each pitstop

4. Outputs the top N drivers (default 3) ordered by;
- Average lap time
- Fastest lap time
- Average pitstop time
- Fastest pitstop time
- Average pit stop time loss
- Smallest pit stop time loss

You can choose your own structure and libraries — the focus is on design, clarity, and correctness.

With that in mind the purpose of this exercise is to showcase your use of Scala so ideally we would ask you avoid larger libraries such as Spark.

---

## 2. Input Data

lap_times.csv
Represents the lap times (in seconds) for each driver. 

pit_times.csv
Represents the pit stop times (in seconds) for each driver. 


---

## 3. Expected Behaviour

### Core Requirements

- **Extract**  

  Read and clean the lap time and pit stop data. Handle missing or malformed lines gracefully.  


- **Transform**  

  Compute the average lap time per driver and identify fastest lap time.

  If pitstop data is provided, compute the average lap time and identify the fastest pit stop. Calculate the average pit stop time loss for each driver.

  Sort drivers in ascending order for each metric.
    - Average lap time
    - Fastest lap time
    - Average pitstop time
    - Fastest pitstop time
    - Average pit stop time loss
    - Smallest pit stop time loss

  Total pit stop loss time = (Pit lap time - Average non-pit lap time) + (Out lap time - Average non-pit lap time)

  Out lap time = Lap time of lap immediately after pitstop

- **Load / Output**  

  Output the **top N** drivers (default 3) in ascending order.  

  Show driver name and relevant time (3 decimal places).  

  Output to both stdout and a file named top_n.csv.

- **CLI Example**

  Feel free to define your own CLI structure, the below is included just as an example of the kind of thing we are looking for:

  ```
  your-cli top --laps lap_times.csv [--pits pit_stops.csv] [--top 3]

  ```


---

## 4. What We'll Look For

- Clear, well-structured code

- A good level of testing   

- Deterministic, reproducible output.

---

## 5. Submission

Please submit:

- Your **source code and tests**.

- A short **README** explaining:

  - How to build and run your solution.  

  - How to run tests.

  - Any assumptions or trade-offs made.  

  - (Optional) Any improvements you've made.

  - (Optional) Any (future) work you would do to make the code "production ready"


---

**Good luck — and enjoy it!**  

We're looking for thoughtful, well-tested, maintainable code, not flashy frameworks.