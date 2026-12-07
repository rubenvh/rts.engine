
(ns rts.adapters.inspector
  (:require [clojure.pprint :refer [pprint]]))

(def *last-state (atom nil))
(def *last-events (atom []))

(defn format-state [game-state]
  (with-out-str (pprint game-state)))

(defn format-events [events]
  (let [last-15 (take-last 15 events)]
    (with-out-str
      (doseq [event last-15]
        (println "---")
        (pprint event)))))

(defn update-inspector [game-state events]
  (reset! *last-state game-state)
  (reset! *last-events events)
  nil)

(defn print-inspector []
  (println "\n========== STATE ==========")
  (println (format-state @*last-state))
  (println "\n========== EVENTS (last 15) ==========")
  (println (format-events @*last-events)))

(defn start-inspector []
  (println "Inspector started. Call (print-inspector) to view state and events."))

