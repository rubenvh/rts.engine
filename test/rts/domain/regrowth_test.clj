(ns rts.domain.regrowth-test
  (:require [clojure.test :refer [deftest is]]
            [rts.domain.regrowth :as regrowth :refer [regrowth-events regrown]]
            [rts.domain.state :refer [evolve]]
            [rts.domain.terrain :as terrain]
            [rts.domain.time :refer [ticks-per-season]]))

(deftest regrowth-follows-the-seasons
  (let [after-one-tick (fn [season] (regrown :food 25 50 season))]
    (is (> (after-one-tick :spring) 25))
    (is (> (after-one-tick :summer) (after-one-tick :spring)))
    (is (== 25 (after-one-tick :autumn)))
    (is (< (after-one-tick :winter) 25))))

(deftest regrowth-stays-between-empty-and-full
  (is (== 50 (regrown :food 50 50 :summer)))
  (is (< 49.99 (regrown :food 49.99 50 :summer) 50.0001))
  (is (== 0 (regrown :food 0 50 :winter)))
  (is (== 0 (regrown :food 0.001 50 :winter))))

(deftest a-kind-without-growth-rates-does-not-change
  ;; e.g. stone: no regrowth on a human timescale, and no withering either
  (doseq [season [:spring :summer :autumn :winter]]
    (is (== 25 (regrown :stone 25 50 season)))))

(defn world [tick deposits]
  {:grid {:width 3 :height 1 :tiles {[1 0] :forest [2 0] :forest}}
   :time {:tick tick}
   :deposits deposits})

(deftest tick-regrows-a-partly-filled-forest-in-spring
  (let [events (regrowth-events (world 0 {[1 0] {:food 25}}))
        changes (:changes (first events))]
    (is (= [:deposits-regrown] (map :type events)))
    (is (pos? (get-in changes [[1 0] :food])))))

(deftest exhausted-forest-without-an-entry-regrows-from-nothing
  (let [changes (:changes (first (regrowth-events (world 0 {}))))]
    (is (= #{[1 0] [2 0]} (set (keys changes))))))

(deftest unchanged-tiles-are-left-out-of-the-event
  (let [changes (:changes (first (regrowth-events (world 0 {[1 0] {:food 50}
                                                             [2 0] {:food 10}}))))]
    (is (= #{[2 0]} (set (keys changes))))))

(deftest nothing-changing-raises-no-event
  ;; full forests in spring, and nothing left to wither in winter
  (is (empty? (regrowth-events (world 0 {[1 0] {:food 50} [2 0] {:food 50}}))))
  (is (empty? (regrowth-events (world (* 3 ticks-per-season) {}))))
  (is (empty? (regrowth-events {:grid {:width 1 :height 1} :time {:tick 0}}))))

(deftest winter-withers-a-forest-to-exactly-zero
  (let [changes (:changes (first (regrowth-events
                                  (world (* 3 ticks-per-season) {[1 0] {:food 3}}))))]
    (is (== -3 (get-in changes [[1 0] :food])))))

(deftest a-state-without-time-starts-in-spring
  (let [state (dissoc (world 0 {[1 0] {:food 25}}) :time)]
    (is (pos? (get-in (first (regrowth-events state)) [:changes [1 0] :food])))))

(deftest every-kind-on-a-tile-appears-in-the-event
  ;; with-redefs temporarily swaps the vars, giving forests a second kind of deposit
  (with-redefs [terrain/terrain-deposits
                (fn [t] (when (= t :forest) {:food {:capacity 50} :nuts {:capacity 20}}))
                regrowth/growth-rates
                {:food {:spring 0.01} :nuts {:spring 0.01}}]
    (let [changes (:changes (first (regrowth-events (world 0 {}))))]
      (is (= #{:food :nuts} (set (keys (get changes [1 0]))))))))

(deftest growth-is-logistic-slow-when-nearly-empty-or-nearly-full
  (let [delta (fn [amount] (- (regrown :food amount 50 :spring) amount))]
    ;; an empty tile still recovers, just slowly
    (is (pos? (delta 0)))
    (is (< (delta 0) (delta 10) (delta 25)))
    (is (> (delta 25) (delta 40) (delta 49)))
    (is (pos? (delta 49)))))

(deftest withering-stays-linear
  ;; only growth is logistic: winter must still reach exactly zero
  (is (== 0 (regrown :food 3 50 :winter)))
  (is (== 0 (regrown :food 0.001 50 :winter))))

(deftest growth-snaps-to-capacity-within-one-percent
  ;; 99% of 50 is 49.5
  (is (== 50 (regrown :food 49.5 50 :spring)))
  (is (== 50 (regrown :food 49.9 50 :summer)))
  ;; a little further away it still grows normally
  (let [after (regrown :food 49 50 :spring)]
    (is (< 49 after 49.5))))

(deftest only-growth-snaps-to-capacity
  ;; autumn does not grow, so a nearly full tile stays as it is
  (is (== 49.9 (regrown :food 49.9 50 :autumn)))
  ;; winter withers a nearly full tile instead of snapping it
  (is (< (regrown :food 49.9 50 :winter) 49.9)))

(deftest a-nearly-full-tile-stops-raising-events
  (let [state (world 0 {[1 0] {:food 49.5} [2 0] {:food 49.9}})
        after (reduce evolve state (regrowth-events state))]
    (is (== 50 (get-in after [:deposits [1 0] :food])))
    (is (== 50 (get-in after [:deposits [2 0] :food])))
    (is (empty? (regrowth-events after)))))
